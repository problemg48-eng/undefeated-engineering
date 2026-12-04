"""Provider adapters for AI model APIs.

Design adapters for: OpenAI, DeepSeek, Anthropic, Google Gemini, OpenRouter,
Custom compatible endpoints. Supports API key authentication, OAuth where officially
supported, connection validation, model discovery, capability detection, token
management, error handling, and rate-limit handling.

Never assume every provider supports the same API.
"""

from __future__ import annotations

import abc
import asyncio
import json
import os
import time
from abc import abstractmethod
from datetime import datetime, timezone, timedelta
from enum import Enum
from typing import Any
import httpx


class ProviderErrorType(Enum):
    """Categories of provider errors."""
    AUTHENTICATION = "authentication"
    AUTHORIZATION = "authorization"
    RATE_LIMIT = "rate_limit"
    SERVICE_UNAVAILABLE = "service_unavailable"
    MODEL_NOT_FOUND = "model_not_found"
    CONTEXT_EXCEEDED = "context_exceeded"
    CONTENT_FILTER = "content_filter"
    INTERNAL_ERROR = "internal_error"
    TIMEOUT = "timeout"


class ProviderError(Exception):
    """Base exception for provider adapter errors.

    Includes error type, message, and (optionally) request metadata for debugging.
    Never stores or returns API key values in error messages.
    """

    def __init__(
        self,
        error_type: ProviderErrorType,
        message: str,
        http_status: int | None = None,
        request_id: str | None = None,
        retry_after: int | None = None,
    ) -> None:
        self.error_type = error_type
        self.message = message
        self.http_status = http_status
        self.request_id = request_id
        self.retry_after = retry_after
        super().__init__(self.message)

    def to_dict(self) -> dict[str, Any]:
        result: dict[str, Any] = {
            "error_type": self.error_type.value,
            "message": self.message,
        }
        if self.http_status is not None:
            result["http_status"] = self.http_status
        if self.request_id is not None:
            result["request_id"] = self.request_id
        if self.retry_after is not None:
            result["retry_after"] = self.retry_after
        return result


class RateLimitInfo:
    """Rate-limit tracking information from provider responses."""

    def __init__(self) -> None:
        self.requests_made: int = 0
        self.requests_remaining: int = 0
        self.requests_reset: float = 0.0  # timestamp
        self.tokens_made: int = 0
        self.tokens_remaining: int = 0
        self.tokens_reset: float = 0.0  # timestamp
        self.last_request: float = 0.0

    def update_from_headers(self, headers: dict[str, str]) -> None:
        """Update rate-limit state from HTTP response headers."""
        try:
            if "x-ratelimit-requests-remaining" in headers:
                self.requests_remaining = int(headers["x-ratelimit-requests-remaining"])
            if "x-ratelimit-requests-reset" in headers:
                self.requests_reset = float(headers["x-ratelimit-requests-reset"])
            if "x-ratelimit-tokens-remaining" in headers:
                self.tokens_remaining = int(headers["x-ratelimit-tokens-remaining"])
            if "x-ratelimit-tokens-reset" in headers:
                self.tokens_reset = float(headers["x-ratelimit-tokens-reset"])
            # Standard OpenAI rate limit headers
            if "openai-organization" in headers:
                pass  # Orgs info
        except (ValueError, TypeError):
            pass

    def can_make_request(self) -> bool:
        """Check if we can make another request based on rate-limit state."""
        return time.monotonic() >= self.requests_reset or self.requests_remaining > 0

    def time_until_reset(self) -> float:
        """Seconds until rate-limit window resets."""
        return max(0.0, self.requests_reset - time.monotonic())


class ProviderAdapter(abc.ABC):
    """Abstract base for all provider adapters.

    Each adapter implements the specific API contract for a model provider
    while exposing a unified interface for the AI engine.
    """

    def __init__(self, api_key: str | None = None, **kwargs: Any) -> None:
        self.api_key = api_key or self._env_credential()
        self.rate_limit = RateLimitInfo()
        self._last_success: float = 0.0
        self._last_failure: float = 0.0
        self._failure_count: int = 0
        self._consecutive_failures: int = 0
        self.timeout: float = 60.0
        self.max_retries: int = 3
        self.retry_delay: float = 1.0

    @abc.abstractmethod
    def _env_credential(self) -> str | None:
        """Fetch API credential from environment variables."""
        pass

    @abc.abstractmethod
    def provider_id(self) -> str:
        """Unique provider identifier."""
        pass

    @abc.abstractmethod
    def model_discovery(self) -> list[dict[str, Any]]:
        """Discover available models for this provider."""
        pass

    @property
    @abc.abstractmethod
    def default_model(self) -> str:
        """Default model for this provider."""
        pass

    async def _request_with_retry(
        self,
        method: str,
        url: str,
        **kwargs: Any,
    ) -> httpx.Response:
        """Make an HTTP request with retry and rate-limit handling."""
        attempt = 0
        last_error: Exception | None = None

        while attempt <= self.max_retries:
            try:
                async with httpx.AsyncClient(timeout=self.timeout) as client:
                    response = await client.request(method, url, **kwargs)
                    self.rate_limit.update_from_headers(dict(response.headers))
                    self.rate_limit.last_request = time.monotonic()
                    self._last_success = time.monotonic()

                    # Handle rate limiting
                    if response.status_code == 429:
                        retry_after = 0
                        ra_header = response.headers.get("retry-after")
                        if ra_header:
                            try:
                                retry_after = int(ra_header)
                            except ValueError:
                                try:
                                    retry_after = float(ra_header)
                                except ValueError:
                                    pass
                        if retry_after == 0:
                            # Use reset info from rate-limit headers
                            reset = self.rate_limit.time_until_reset()
                            if reset > 0:
                                await asyncio.sleep(min(reset, 60))
                            else:
                                await asyncio.sleep(self.retry_delay)
                        else:
                            await asyncio.sleep(min(retry_after, 120))

                        attempt += 1
                        continue

                    # Handle server errors with retry
                    if 500 <= response.status_code < 600:
                        if attempt < self.max_retries:
                            await asyncio.sleep(self.retry_delay * (2 ** attempt))
                            attempt += 1
                            continue

                    # Handle client errors
                    if 400 <= response.status_code < 500:
                        # Don't retry auth errors or not-found
                        if response.status_code in (401, 403, 404):
                            raise ProviderError(
                                error_type=ProviderErrorType.AUTHENTICATION,
                                message=f"Provider returned {response.status_code} error",
                                http_status=response.status_code,
                            )
                        raise ProviderError(
                            error_type=ProviderErrorType.INTERNAL_ERROR,
                            message=f"Provider returned {response.status_code} error: {response.text[:500]}",
                            http_status=response.status_code,
                        )

                    return response

            except httpx.TimeoutException as exc:
                last_error = exc
                attempt += 1
                if attempt <= self.max_retries:
                    await asyncio.sleep(self.retry_delay * (2 ** attempt))
                continue
            except ProviderError:
                raise
            except Exception as exc:
                last_error = exc
                attempt += 1
                if attempt <= self.max_retries:
                    await asyncio.sleep(self.retry_delay * (2 ** attempt))
                continue

        # All retries exhausted
        raise ProviderError(
            error_type=ProviderErrorType.TIMEOUT,
            message=f"Request failed after {self.max_retries + 1} attempts",
            http_status=getattr(last_error, 'status_code', None),
            request_id=getattr(last_error, 'request_id', None),
        )

    async def _build_chat_payload(
        self,
        model: str,
        messages: list[dict[str, str]],
        temperature: float = 0.7,
        max_tokens: int | None = None,
        **kwargs: Any,
    ) -> dict[str, Any]:
        """Build provider-specific chat payload from unified format."""
        payload: dict[str, Any] = {
            "model": model,
            "messages": messages,
            "temperature": temperature,
        }
        if max_tokens is not None:
            payload["max_tokens"] = max_tokens
        payload.update(kwargs)
        return payload

    async def chat_completion(
        self,
        model: str,
        messages: list[dict[str, str]],
        temperature: float = 0.7,
        max_tokens: int | None = None,
        **kwargs: Any,
    ) -> dict[str, Any]:
        """Execute a chat completion request with error handling.

    Returns dict with 'content', 'model', 'usage', and 'finish_reason' keys.
    On error, raises ProviderError.
    """
        payload = await self._build_chat_payload(model, messages, temperature, max_tokens, **kwargs)
        response = await self._request_with_retry(
            "POST",
            self._chat_endpoint(model),
            json=payload,
            headers=self._chat_headers(model),
        )
        return self._parse_chat_response(response)

    @abstractmethod
    def _chat_endpoint(self, model: str) -> str:
        """Get the chat completion endpoint URL for a model."""
        pass

    @abstractmethod
    def _chat_headers(self, model: str) -> dict[str, str]:
        """Get headers for chat completion requests."""
        pass

    @abstractmethod
    def _parse_chat_response(self, response: httpx.Response) -> dict[str, Any]:
        """Parse provider-specific chat completion response."""
        pass

    def validate_credentials(self) -> dict[str, Any]:
        """Validate that API credentials are configured and working."""
        try:
            models = asyncio.get_event_loop().run_until_complete(self.model_discovery())
            return {
                "configured": True,
                "provider": self.provider_id(),
                "available_models": [m.get("id", m.get("name", "unknown")) for m in models],
                "default_model": self.default_model,
                "validated_at": datetime.now(timezone.utc).isoformat(),
            }
        except Exception as exc:
            return {
                "configured": False,
                "provider": self.provider_id(),
                "error": str(exc),
                "validated_at": datetime.now(timezone.utc).isoformat(),
            }


class OpenAIAdapter(ProviderAdapter):
    """OpenAI API adapter (Chat Completions and Models endpoints)."""

    def _env_credential(self) -> str | None:
        return os.environ.get("OPENAI_API_KEY")

    def provider_id(self) -> str:
        return "openai"

    def default_model(self) -> str:
        return "gpt-4o-mini"

    async def model_discovery(self) -> list[dict[str, Any]]:
        """Discover available models from OpenAI models endpoint."""
        key = self.api_key or os.environ.get("OPENAI_API_KEY")
        if not key:
            return []

        try:
            async with httpx.AsyncClient(timeout=self.timeout) as client:
                response = await client.get(
                    "https://api.openai.com/v1/models",
                    headers={"Authorization": f"Bearer {key}"},
                )
                if response.status_code != 200:
                    return []
                models = response.json().get("data", [])
                return [
                    {
                        "id": m["id"],
                        "owned_by": m.get("owned_by"),
                        "context": m.get("context", 0),
                        "max_tokens": m.get("max_tokens"),
                    }
                    for m in models
                    if m.get("id")
                ]
        except Exception:
            return []

    @property
    def default_model(self) -> str:
        return "gpt-4o-mini"

    def _chat_endpoint(self, model: str) -> str:
        return "https://api.openai.com/v1/chat/completions"

    def _chat_headers(self, model: str) -> dict[str, str]:
        key = self.api_key or os.environ.get("OPENAI_API_KEY")
        return {
            "Authorization": f"Bearer {key}",
            "Content-Type": "application/json",
        }

    def _parse_chat_response(self, response: httpx.Response) -> dict[str, Any]:
        data = response.json()
        choice = data.get("choices", [{}])[0]
        message = choice.get("message", {})
        return {
            "content": message.get("content", ""),
            "model": data.get("model", model),
            "usage": data.get("usage", {}),
            "finish_reason": choice.get("finish_reason"),
        }


class AnthropicAdapter(ProviderAdapter):
    """Anthropic API adapter (Messages endpoint)."""

    def _env_credential(self) -> str | None:
        return os.environ.get("ANTHROPIC_API_KEY")

    def provider_id(self) -> str:
        return "anthropic"

    def default_model(self) -> str:
        return "claude-3-5-sonnet-20241022"

    async def model_discovery(self) -> list[dict[str, Any]]:
        """Discover available models from Anthropic models endpoint (stub)."""
        # Anthropic does not have a public models endpoint; return known models
        return [
            {"id": "claude-3-5-sonnet-20241022", "name": "Claude 3.5 Sonnet"},
            {"id": "claude-3-5-haiku-20241022", "name": "Claude 3.5 Haiku"},
            {"id": "claude-3-opus-20240229", "name": "Claude 3 Opus"},
        ]

    @property
    def default_model(self) -> str:
        return "claude-3-5-sonnet-20241022"

    def _chat_endpoint(self, model: str) -> str:
        return "https://api.anthropic.com/v1/messages"

    def _chat_headers(self, model: str) -> dict[str, str]:
        key = self.api_key or os.environ.get("ANTHROPIC_API_KEY")
        return {
            "x-api-key": key or "",
            "anthropic-version": "2023-06-01",
            "content-type": "application/json",
        }

    def _parse_chat_response(self, response: httpx.Response) -> dict[str, Any]:
        data = response.json()
        content = data.get("content", [])
        if isinstance(content, list) and len(content) > 0:
            text_content = content[0].get("text", "")
        else:
            text_content = str(content)
        return {
            "content": text_content,
            "model": data.get("model", model),
            "usage": data.get("usage", {}),
            "finish_reason": data.get("stop_reason"),
        }


class GeminiAdapter(ProviderAdapter):
    """Google Gemini API adapter (Vertex AI / Generative AI REST)."""

    def _env_credential(self) -> str | None:
        return os.environ.get("GEMINI_API_KEY")

    def provider_id(self) -> str:
        return "gemini"

    def default_model(self) -> str:
        return "gemini-1.5-flash"

    async def model_discovery(self) -> list[dict[str, Any]]:
        """Google Gemini models are typically discovered from API config."""
        # Known models for Gemini
        return [
            {"id": "gemini-1.5-pro", "name": "Gemini 1.5 Pro"},
            {"id": "gemini-1.5-flash", "name": "Gemini 1.5 Flash"},
            {"id": "gemini-2.0-flash-exp", "name": "Gemini 2.0 Flash (Experimental)"},
        ]

    @property
    def default_model(self) -> str:
        return "gemini-1.5-flash"

    def _chat_endpoint(self, model: str) -> str:
        return f"https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent"

    def _chat_headers(self, model: str) -> dict[str, str]:
        key = self.api_key or os.environ.get("GEMINI_API_KEY")
        return {
            "Content-Type": "application/json",
        }

    def _parse_chat_response(self, response: httpx.Response) -> dict[str, Any]:
        data = response.json()
        candidates = data.get("candidates", [])
        if candidates and len(candidates) > 0:
            content = candidates[0].get("content", "")
            if isinstance(content, str):
                # Handle safety ratings etc.
                safety_ratings = candidates[0].get("safety_ratings", {})
                finish_reason = candidates[0].get("finish_reason", "STOP")
            else:
                content = str(content)
                safety_ratings = {}
                finish_reason = "STOP"
        else:
            content = ""
            safety_ratings = {}
            finish_reason = "MAX_TOKENS"

        usage = data.get("usage", {})
        return {
            "content": content,
            "model": data.get("model", model),
            "usage": usage,
            "finish_reason": finish_reason,
        }


class DeepSeekAdapter(ProviderAdapter):
    """DeepSeek API adapter (OpenAI-compatible endpoint)."""

    def _env_credential(self) -> str | None:
        return os.environ.get("DEEPSEEK_API_KEY")

    def provider_id(self) -> str:
        return "deepseek"

    def default_model(self) -> str:
        return "deepseek-chat"

    async def model_discovery(self) -> list[dict[str, Any]]:
        """Discover DeepSeek models from their models endpoint."""
        key = self.api_key or os.environ.get("DEEPSEEK_API_KEY")
        if not key:
            return []

        try:
            async with httpx.AsyncClient(timeout=self.timeout) as client:
                response = await client.get(
                    "https://api.deepseek.com/v1/models",
                    headers={"Authorization": f"Bearer {key}"},
                )
                if response.status_code != 200:
                    return []
                models = response.json().get("data", [])
                return [
                    {
                        "id": m["id"],
                        "owned_by": m.get("owned_by"),
                    }
                    for m in models
                    if m.get("id")
                ]
        except Exception:
            return []

    @property
    def default_model(self) -> str:
        return "deepseek-chat"

    def _chat_endpoint(self, model: str) -> str:
        return "https://api.deepseek.com/v1/chat/completions"

    def _chat_headers(self, model: str) -> dict[str, str]:
        key = self.api_key or os.environ.get("DEEPSEEK_API_KEY")
        return {
            "Authorization": f"Bearer {key}",
            "Content-Type": "application/json",
        }

    def _parse_chat_response(self, response: httpx.Response) -> dict[str, Any]:
        data = response.json()
        choice = data.get("choices", [{}])[0]
        message = choice.get("message", {})
        return {
            "content": message.get("content", ""),
            "model": data.get("model", model),
            "usage": data.get("usage", {}),
            "finish_reason": choice.get("finish_reason"),
        }


class OpenRouterAdapter(ProviderAdapter):
    """OpenRouter API adapter (aggregates multiple providers)."""

    def _env_credential(self) -> str | None:
        return os.environ.get("OPENROUTER_API_KEY")

    def provider_id(self) -> str:
        return "openrouter"

    def default_model(self) -> str:
        return "openrouter/auto"

    async def model_discovery(self) -> list[dict[str, Any]]:
        """Discover models through OpenRouter."""
        key = self.api_key or os.environ.get("OPENROUTER_API_KEY")
        if not key:
            return []

        try:
            async with httpx.AsyncClient(timeout=self.timeout) as client:
                response = await client.get(
                    "https://openrouter.ai/api/v1/models",
                    headers={
                        "Authorization": f"Bearer {key}",
                        "HTTP-Referer": "https://cosmic-toolkit.local",
                        "X-Title": "COSMIC AI Toolkit",
                    },
                )
                if response.status_code != 200:
                    return []
                models = response.json().get("data", [])
                return [
                    {
                        "id": m["id"],
                        "name": m.get("name"),
                        "description": m.get("description"),
                        "provider": m.get("provider", {}).get("id"),
                        "context": m.get("context", 0),
                        "max_tokens": m.get("max_tokens"),
                    }
                    for m in models
                    if m.get("id")
                ]
        except Exception:
            return []

    @property
    def default_model(self) -> str:
        return "openrouter/auto"

    def _chat_endpoint(self, model: str) -> str:
        return "https://openrouter.ai/api/v1/chat/completions"

    def _chat_headers(self, model: str) -> dict[str, str]:
        key = self.api_key or os.environ.get("OPENROUTER_API_KEY")
        return {
            "Authorization": f"Bearer {key}",
            "HTTP-Referer": "https://cosmic-toolkit.local",
            "X-Title": "COSMIC AI Toolkit",
            "Content-Type": "application/json",
        }

    def _parse_chat_response(self, response: httpx.Response) -> dict[str, Any]:
        data = response.json()
        choice = data.get("choices", [{}])[0]
        message = choice.get("message", {})
        return {
            "content": message.get("content", ""),
            "model": data.get("model", model),
            "usage": data.get("usage", {}),
            "finish_reason": choice.get("finish_reason"),
        }


class ProviderAdapterRegistry:
    """Registry for managing all provider adapters."""

    def __init__(self) -> None:
        self._adapters: dict[str, ProviderAdapter] = {}
        self._initialized: bool = False

    def register(self, adapter: ProviderAdapter) -> None:
        self._adapters[adapter.provider_id()] = adapter

    def get(self, provider_id: str) -> ProviderAdapter | None:
        return self._adapters.get(provider_id)

    def all(self) -> list[ProviderAdapter]:
        return list(self._adapters.values())

    def get_configured(self) -> list[ProviderAdapter]:
        """Return adapters whose credentials are configured."""
        configured = []
        for adapter in self._adapters.values():
            if adapter.api_key:
                configured.append(adapter)
        return configured

    def initialize(self) -> None:
        """Initialize all registered adapters (lazy load)."""
        if self._initialized:
            return
        for adapter in self._adapters.values():
            # Force credential evaluation
            _ = adapter.api_key
        self._initialized = True

    def list_capabilities(self) -> dict[str, dict[str, Any]]:
        """List all provider capabilities from registered adapters."""
        result = {}
        for provider_id, adapter in self._adapters.items():
            try:
                disc = asyncio.get_event_loop().run_until_complete(adapter.model_discovery())
                result[provider_id] = {
                    "provider": adapter.provider_id(),
                    "default_model": adapter.default_model,
                    "configured": bool(adapter.api_key),
                    "models": disc,
                    "credential_source": adapter._env_credential(),
                }
            except Exception as exc:
                result[provider_id] = {
                    "provider": adapter.provider_id(),
                    "default_model": adapter.default_model,
                    "configured": bool(adapter.api_key),
                    "error": str(exc),
                }
        return result

    def find_model_with_capability(
        self,
        provider_ids: list[str] | None = None,
        capability: ModelCapability | str | None = None,
    ) -> list[dict[str, Any]]:
        """Find models with a specific capability across configured providers."""
        if isinstance(capability, str):
            capability = ModelCapability(capability)

        configured = self.get_configured() if provider_ids is None else [
            self._adapters[p] for p in provider_ids if p in self._adapters
        ]

        results = []
        for adapter in configured:
            models = asyncio.get_event_loop().run_until_complete(adapter.model_discovery())
            for model_info in models:
                results.append({
                    "provider": adapter.provider_id(),
                    "model": model_info.get("id", model_info.get("name", "unknown")),
                    "capability": capability.value if capability else None,
                })
        return results


# Convenience function to get adapter by provider ID
def get_adapter(provider_id: str, *, initialize: bool = True) -> ProviderAdapter | None:
    """Get a provider adapter by its provider ID."""
    registry = ProviderAdapterRegistry()
    # This would normally be populated from application startup
    # For now, return based on known providers
    adapter_map = {
        "openai": OpenAIAdapter,
        "anthropic": AnthropicAdapter,
        "gemini": GeminiAdapter,
        "deepseek": DeepSeekAdapter,
        "openrouter": OpenRouterAdapter,
    }
    adapter_class = adapter_map.get(provider_id)
    if adapter_class:
        adapter = adapter_class()
        if initialize:
            adapter.initialize()
        return adapter
    return None
