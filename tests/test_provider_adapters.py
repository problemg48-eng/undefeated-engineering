"""Tests for provider adapter infrastructure."""

import unittest
import asyncio
from unittest.mock import patch, AsyncMock, MagicMock

from apps.api.ue.provider_adapters import (
    OpenAIAdapter,
    AnthropicAdapter,
    GeminiAdapter,
    DeepSeekAdapter,
    OpenRouterAdapter,
    ProviderError,
    ProviderErrorType,
    RateLimitInfo,
    ProviderAdapterRegistry,
)


class ProviderAdapterTests(unittest.TestCase):
    def test_openai_default_model(self):
        adapter = OpenAIAdapter()
        self.assertEqual(adapter.default_model, "gpt-4o-mini")
        self.assertEqual(adapter.provider_id(), "openai")

    def test_anthropic_default_model(self):
        adapter = AnthropicAdapter()
        self.assertEqual(adapter.default_model, "claude-3-5-sonnet-20241022")
        self.assertEqual(adapter.provider_id(), "anthropic")

    def test_gemini_default_model(self):
        adapter = GeminiAdapter()
        self.assertEqual(adapter.default_model, "gemini-1.5-flash")
        self.assertEqual(adapter.provider_id(), "gemini")

    def test_deepseek_default_model(self):
        adapter = DeepSeekAdapter()
        self.assertEqual(adapter.default_model, "deepseek-chat")
        self.assertEqual(adapter.provider_id(), "deepseek")

    def test_openrouter_default_model(self):
        adapter = OpenRouterAdapter()
        self.assertEqual(adapter.default_model, "openrouter/auto")
        self.assertEqual(adapter.provider_id(), "openrouter")


class RateLimitTests(unittest.TestCase):
    def test_rate_limit_update_from_headers(self):
        info = RateLimitInfo()
        headers = {
            "x-ratelimit-requests-remaining": "5",
            "x-ratelimit-requests-reset": "100.0",
            "x-ratelimit-tokens-remaining": "100",
            "x-ratelimit-tokens-reset": "200.0",
        }
        info.update_from_headers(headers)
        self.assertEqual(info.requests_remaining, 5)
        self.assertEqual(info.requests_reset, 100.0)
        self.assertEqual(info.tokens_remaining, 100)
        self.assertEqual(info.tokens_reset, 200.0)

    def test_can_make_request_after_reset(self):
        info = RateLimitInfo()
        info.requests_reset = 0
        self.assertTrue(info.can_make_request())

    def test_cannot_make_request_before_reset(self):
        info = RateLimitInfo()
        info.requests_reset = float("inf")
        self.assertFalse(info.can_make_request())


class RegistryTests(unittest.TestCase):
    def test_register_and_get_adapter(self):
        registry = ProviderAdapterRegistry()
        adapter = OpenAIAdapter()
        registry.register(adapter)
        self.assertEqual(registry.get("openai"), adapter)

    def test_get_unknown_adapter(self):
        registry = ProviderAdapterRegistry()
        self.assertIsNone(registry.get("unknown-provider"))

    def test_get_configured(self):
        registry = ProviderAdapterRegistry()
        registry.register(OpenAIAdapter(api_key="test-key"))
        registry.register(AnthropicAdapter(api_key=None))
        configured = registry.get_configured()
        self.assertEqual(len(configured), 1)
        self.assertEqual(configured[0].provider_id(), "openai")


class ProviderErrorTests(unittest.TestCase):
    def test_provider_error_to_dict(self):
        err = ProviderError(
            error_type=ProviderErrorType.RATE_LIMIT,
            message="Rate limit exceeded",
            http_status=429,
            retry_after=30,
        )
        d = err.to_dict()
        self.assertEqual(d["error_type"], "rate_limit")
        self.assertEqual(d["http_status"], 429)
        self.assertEqual(d["retry_after"], 30)

    def test_provider_error_no_key_exposure(self):
        err = ProviderError(
            error_type=ProviderErrorType.AUTHENTICATION,
            message="Invalid credentials",
        )
        d = err.to_dict()
        self.assertNotIn("api_key", d)
        self.assertNotIn("secret", str(d))


if __name__ == "__main__":
    unittest.main()
