"""Universal Model Capability Registry.

Provides structured capability metadata separate from external tools and execution engines.
A coding model must be able to orchestrate an image or video workflow through compatible
tools without falsely claiming native generation capabilities.
"""

from __future__ import annotations

from dataclasses import dataclass, field
from enum import Enum
from typing import Any
import json


class ModelCapability(str, Enum):
    """Core model capabilities - what the model itself can do natively."""
    TEXT = "text"
    REASONING = "reasoning"
    CODING = "coding"
    IMAGE_GENERATION = "image-generation"
    IMAGE_EDITING = "image-editing"
    IMAGE_UNDERSTANDING = "image-understanding"
    VIDEO_GENERATION = "video-generation"
    VIDEO_UNDERSTANDING = "video-understanding"
    AUDIO_GENERATION = "audio-generation"
    AUDIO_UNDERSTANDING = "audio-understanding"
    TOOL_CALLING = "tool-calling"
    STRUCTURED_OUTPUT = "structured-output"
    VISION = "vision"


class ToolCapability(str, Enum):
    """External tool/execution engine capabilities - not native to models."""
    IMAGE_GENERATION_TOOL = "image-generation-tool"
    IMAGE_EDITING_TOOL = "image-editing-tool"
    VIDEO_GENERATION_TOOL = "video-generation-tool"
    VIDEO_PROCESSING_TOOL = "video-processing-tool"
    AUDIO_PROCESSING_TOOL = "audio-processing-tool"
    WEB_SEARCH = "web-search"
    FILE_SYSTEM = "file-system"
    CODE_EXECUTION = "code-execution"
    DATABASE = "database"
    HTTP_CLIENT = "http-client"


@dataclass(frozen=True)
class ModelProfile:
    """Complete model capability profile."""
    model_id: str
    provider_id: str
    display_name: str
    capabilities: frozenset[ModelCapability] = field(default_factory=frozenset)
    max_context_tokens: int | None = None
    max_output_tokens: int | None = None
    supports_streaming: bool = False
    supports_json_mode: bool = False
    supports_parallel_tool_calls: bool = False
    input_modalities: frozenset[str] = field(default_factory=frozenset)
    output_modalities: frozenset[str] = field(default_factory=frozenset)
    metadata: dict[str, Any] = field(default_factory=dict)

    def has_capability(self, cap: ModelCapability) -> bool:
        return cap in self.capabilities

    def to_dict(self) -> dict[str, Any]:
        return {
            "model_id": self.model_id,
            "provider_id": self.provider_id,
            "display_name": self.display_name,
            "capabilities": sorted([c.value for c in self.capabilities]),
            "max_context_tokens": self.max_context_tokens,
            "max_output_tokens": self.max_output_tokens,
            "supports_streaming": self.supports_streaming,
            "supports_json_mode": self.supports_json_mode,
            "supports_parallel_tool_calls": self.supports_parallel_tool_calls,
            "input_modalities": sorted(self.input_modalities),
            "output_modalities": sorted(self.output_modalities),
            "metadata": self.metadata,
        }

    @classmethod
    def from_dict(cls, data: dict[str, Any]) -> ModelProfile:
        return cls(
            model_id=data["model_id"],
            provider_id=data["provider_id"],
            display_name=data["display_name"],
            capabilities=frozenset(ModelCapability(c) for c in data.get("capabilities", [])),
            max_context_tokens=data.get("max_context_tokens"),
            max_output_tokens=data.get("max_output_tokens"),
            supports_streaming=data.get("supports_streaming", False),
            supports_json_mode=data.get("supports_json_mode", False),
            supports_parallel_tool_calls=data.get("supports_parallel_tool_calls", False),
            input_modalities=frozenset(data.get("input_modalities", [])),
            output_modalities=frozenset(data.get("output_modalities", [])),
            metadata=data.get("metadata", {}),
        )


@dataclass(frozen=True)
class ToolProfile:
    """External tool/execution engine profile."""
    tool_id: str
    display_name: str
    capabilities: frozenset[ToolCapability] = field(default_factory=frozenset)
    requires_approval: bool = True
    config_schema: dict[str, Any] = field(default_factory=dict)
    metadata: dict[str, Any] = field(default_factory=dict)

    def has_capability(self, cap: ToolCapability) -> bool:
        return cap in self.capabilities

    def to_dict(self) -> dict[str, Any]:
        return {
            "tool_id": self.tool_id,
            "display_name": self.display_name,
            "capabilities": sorted([c.value for c in self.capabilities]),
            "requires_approval": self.requires_approval,
            "config_schema": self.config_schema,
            "metadata": self.metadata,
        }


class CapabilityRegistry:
    """Registry for model and tool capabilities."""

    def __init__(self) -> None:
        self._models: dict[str, ModelProfile] = {}
        self._tools: dict[str, ToolProfile] = {}
        self._provider_models: dict[str, list[str]] = {}

    def register_model(self, profile: ModelProfile) -> None:
        key = f"{profile.provider_id}:{profile.model_id}"
        self._models[key] = profile
        if profile.provider_id not in self._provider_models:
            self._provider_models[profile.provider_id] = []
        if profile.model_id not in self._provider_models[profile.provider_id]:
            self._provider_models[profile.provider_id].append(profile.model_id)

    def register_tool(self, profile: ToolProfile) -> None:
        self._tools[profile.tool_id] = profile

    def get_model(self, provider_id: str, model_id: str) -> ModelProfile | None:
        return self._models.get(f"{provider_id}:{model_id}")

    def get_tool(self, tool_id: str) -> ToolProfile | None:
        return self._tools.get(tool_id)

    def list_models(self, provider_id: str | None = None) -> list[ModelProfile]:
        if provider_id:
            return [self._models[f"{provider_id}:{mid}"] for mid in self._provider_models.get(provider_id, [])]
        return list(self._models.values())

    def list_tools(self) -> list[ToolProfile]:
        return list(self._tools.values())

    def find_models_with_capability(self, capability: ModelCapability) -> list[ModelProfile]:
        return [m for m in self._models.values() if m.has_capability(capability)]

    def find_tools_with_capability(self, capability: ToolCapability) -> list[ToolProfile]:
        return [t for t in self._tools.values() if t.has_capability(capability)]

    def can_orchestrate_workflow(self, model_id: str, provider_id: str, required_tool_caps: list[ToolCapability]) -> dict[str, Any]:
        """Check if a model can orchestrate a workflow requiring specific tool capabilities.

        Returns analysis of what the model can do natively vs what requires tools.
        """
        model = self.get_model(provider_id, model_id)
        if not model:
            return {"error": f"Model {provider_id}:{model_id} not found"}

        native_caps = model.capabilities
        missing_tool_caps = []
        available_tools = {}

        for tool_cap in required_tool_caps:
            tools = self.find_tools_with_capability(tool_cap)
            if tools:
                available_tools[tool_cap.value] = [t.tool_id for t in tools]
            else:
                missing_tool_caps.append(tool_cap.value)

        return {
            "model": f"{provider_id}:{model_id}",
            "native_capabilities": sorted([c.value for c in native_caps]),
            "can_natively_generate_image": ModelCapability.IMAGE_GENERATION in native_caps,
            "can_natively_generate_video": ModelCapability.VIDEO_GENERATION in native_caps,
            "can_natively_edit_image": ModelCapability.IMAGE_EDITING in native_caps,
            "can_natively_understand_image": ModelCapability.IMAGE_UNDERSTANDING in native_caps or ModelCapability.VISION in native_caps,
            "can_call_tools": ModelCapability.TOOL_CALLING in native_caps,
            "required_tool_capabilities": [c.value for c in required_tool_caps],
            "available_tools": available_tools,
            "missing_tool_capabilities": missing_tool_caps,
            "can_orchestrate": len(missing_tool_caps) == 0 and (ModelCapability.TOOL_CALLING in native_caps or len(required_tool_caps) == 0),
        }

    def to_json(self) -> str:
        return json.dumps({
            "models": {k: v.to_dict() for k, v in self._models.items()},
            "tools": {k: v.to_dict() for k, v in self._tools.items()},
        }, indent=2)

    @classmethod
    def from_json(cls, data: str) -> CapabilityRegistry:
        registry = cls()
        parsed = json.loads(data)
        for key, model_data in parsed.get("models", {}).items():
            registry.register_model(ModelProfile.from_dict(model_data))
        for key, tool_data in parsed.get("tools", {}).items():
            registry.register_tool(ToolProfile(
                tool_id=tool_data["tool_id"],
                display_name=tool_data["display_name"],
                capabilities=frozenset(ToolCapability(c) for c in tool_data.get("capabilities", [])),
                requires_approval=tool_data.get("requires_approval", True),
                config_schema=tool_data.get("config_schema", {}),
                metadata=tool_data.get("metadata", {}),
            ))
        return registry


# Built-in model profiles for known providers
def create_default_registry() -> CapabilityRegistry:
    """Create registry with known model profiles (directory metadata, not discovered)."""
    registry = CapabilityRegistry()

    # OpenAI models
    registry.register_model(ModelProfile(
        model_id="gpt-4o",
        provider_id="openai",
        display_name="GPT-4o",
        capabilities=frozenset([
            ModelCapability.TEXT,
            ModelCapability.REASONING,
            ModelCapability.CODING,
            ModelCapability.IMAGE_UNDERSTANDING,
            ModelCapability.VISION,
            ModelCapability.TOOL_CALLING,
            ModelCapability.STRUCTURED_OUTPUT,
        ]),
        max_context_tokens=128000,
        max_output_tokens=16384,
        supports_streaming=True,
        supports_json_mode=True,
        supports_parallel_tool_calls=True,
        input_modalities=frozenset(["text", "image"]),
        output_modalities=frozenset(["text"]),
    ))

    registry.register_model(ModelProfile(
        model_id="gpt-4o-mini",
        provider_id="openai",
        display_name="GPT-4o mini",
        capabilities=frozenset([
            ModelCapability.TEXT,
            ModelCapability.REASONING,
            ModelCapability.CODING,
            ModelCapability.IMAGE_UNDERSTANDING,
            ModelCapability.VISION,
            ModelCapability.TOOL_CALLING,
            ModelCapability.STRUCTURED_OUTPUT,
        ]),
        max_context_tokens=128000,
        max_output_tokens=16384,
        supports_streaming=True,
        supports_json_mode=True,
        supports_parallel_tool_calls=True,
        input_modalities=frozenset(["text", "image"]),
        output_modalities=frozenset(["text"]),
    ))

    registry.register_model(ModelProfile(
        model_id="dall-e-3",
        provider_id="openai",
        display_name="DALL-E 3",
        capabilities=frozenset([
            ModelCapability.IMAGE_GENERATION,
        ]),
        max_context_tokens=None,
        max_output_tokens=None,
        supports_streaming=False,
        supports_json_mode=False,
        supports_parallel_tool_calls=False,
        input_modalities=frozenset(["text"]),
        output_modalities=frozenset(["image"]),
    ))

    # Anthropic models
    registry.register_model(ModelProfile(
        model_id="claude-3-5-sonnet-20241022",
        provider_id="anthropic",
        display_name="Claude 3.5 Sonnet",
        capabilities=frozenset([
            ModelCapability.TEXT,
            ModelCapability.REASONING,
            ModelCapability.CODING,
            ModelCapability.IMAGE_UNDERSTANDING,
            ModelCapability.VISION,
            ModelCapability.TOOL_CALLING,
            ModelCapability.STRUCTURED_OUTPUT,
        ]),
        max_context_tokens=200000,
        max_output_tokens=8192,
        supports_streaming=True,
        supports_json_mode=True,
        supports_parallel_tool_calls=True,
        input_modalities=frozenset(["text", "image"]),
        output_modalities=frozenset(["text"]),
    ))

    registry.register_model(ModelProfile(
        model_id="claude-3-5-haiku-20241022",
        provider_id="anthropic",
        display_name="Claude 3.5 Haiku",
        capabilities=frozenset([
            ModelCapability.TEXT,
            ModelCapability.REASONING,
            ModelCapability.CODING,
            ModelCapability.IMAGE_UNDERSTANDING,
            ModelCapability.VISION,
            ModelCapability.TOOL_CALLING,
            ModelCapability.STRUCTURED_OUTPUT,
        ]),
        max_context_tokens=200000,
        max_output_tokens=8192,
        supports_streaming=True,
        supports_json_mode=True,
        supports_parallel_tool_calls=True,
        input_modalities=frozenset(["text", "image"]),
        output_modalities=frozenset(["text"]),
    ))

    # Google Gemini models
    registry.register_model(ModelProfile(
        model_id="gemini-1.5-pro",
        provider_id="gemini",
        display_name="Gemini 1.5 Pro",
        capabilities=frozenset([
            ModelCapability.TEXT,
            ModelCapability.REASONING,
            ModelCapability.CODING,
            ModelCapability.IMAGE_UNDERSTANDING,
            ModelCapability.VIDEO_UNDERSTANDING,
            ModelCapability.AUDIO_UNDERSTANDING,
            ModelCapability.VISION,
            ModelCapability.TOOL_CALLING,
            ModelCapability.STRUCTURED_OUTPUT,
        ]),
        max_context_tokens=2000000,
        max_output_tokens=8192,
        supports_streaming=True,
        supports_json_mode=True,
        supports_parallel_tool_calls=True,
        input_modalities=frozenset(["text", "image", "video", "audio", "pdf"]),
        output_modalities=frozenset(["text"]),
    ))

    registry.register_model(ModelProfile(
        model_id="gemini-1.5-flash",
        provider_id="gemini",
        display_name="Gemini 1.5 Flash",
        capabilities=frozenset([
            ModelCapability.TEXT,
            ModelCapability.REASONING,
            ModelCapability.CODING,
            ModelCapability.IMAGE_UNDERSTANDING,
            ModelCapability.VIDEO_UNDERSTANDING,
            ModelCapability.AUDIO_UNDERSTANDING,
            ModelCapability.VISION,
            ModelCapability.TOOL_CALLING,
            ModelCapability.STRUCTURED_OUTPUT,
        ]),
        max_context_tokens=1000000,
        max_output_tokens=8192,
        supports_streaming=True,
        supports_json_mode=True,
        supports_parallel_tool_calls=True,
        input_modalities=frozenset(["text", "image", "video", "audio", "pdf"]),
        output_modalities=frozenset(["text"]),
    ))

    registry.register_model(ModelProfile(
        model_id="gemini-2.0-flash-exp",
        provider_id="gemini",
        display_name="Gemini 2.0 Flash (Experimental)",
        capabilities=frozenset([
            ModelCapability.TEXT,
            ModelCapability.REASONING,
            ModelCapability.CODING,
            ModelCapability.IMAGE_UNDERSTANDING,
            ModelCapability.VIDEO_UNDERSTANDING,
            ModelCapability.AUDIO_UNDERSTANDING,
            ModelCapability.IMAGE_GENERATION,
            ModelCapability.IMAGE_EDITING,
            ModelCapability.VISION,
            ModelCapability.TOOL_CALLING,
            ModelCapability.STRUCTURED_OUTPUT,
        ]),
        max_context_tokens=1000000,
        max_output_tokens=8192,
        supports_streaming=True,
        supports_json_mode=True,
        supports_parallel_tool_calls=True,
        input_modalities=frozenset(["text", "image", "video", "audio", "pdf"]),
        output_modalities=frozenset(["text", "image"]),
    ))

    # DeepSeek models
    registry.register_model(ModelProfile(
        model_id="deepseek-chat",
        provider_id="deepseek",
        display_name="DeepSeek V3",
        capabilities=frozenset([
            ModelCapability.TEXT,
            ModelCapability.REASONING,
            ModelCapability.CODING,
            ModelCapability.TOOL_CALLING,
            ModelCapability.STRUCTURED_OUTPUT,
        ]),
        max_context_tokens=64000,
        max_output_tokens=8192,
        supports_streaming=True,
        supports_json_mode=True,
        supports_parallel_tool_calls=True,
        input_modalities=frozenset(["text"]),
        output_modalities=frozenset(["text"]),
    ))

    registry.register_model(ModelProfile(
        model_id="deepseek-reasoner",
        provider_id="deepseek",
        display_name="DeepSeek R1",
        capabilities=frozenset([
            ModelCapability.TEXT,
            ModelCapability.REASONING,
            ModelCapability.CODING,
        ]),
        max_context_tokens=64000,
        max_output_tokens=8192,
        supports_streaming=True,
        supports_json_mode=False,
        supports_parallel_tool_calls=False,
        input_modalities=frozenset(["text"]),
        output_modalities=frozenset(["text"]),
    ))

    # OpenRouter (aggregated - these are directory entries only)
    registry.register_model(ModelProfile(
        model_id="openrouter/auto",
        provider_id="openrouter",
        display_name="OpenRouter (Auto-routed)",
        capabilities=frozenset([
            ModelCapability.TEXT,
            ModelCapability.REASONING,
            ModelCapability.CODING,
        ]),
        max_context_tokens=None,
        max_output_tokens=None,
        supports_streaming=True,
        supports_json_mode=True,
        supports_parallel_tool_calls=False,
        input_modalities=frozenset(["text"]),
        output_modalities=frozenset(["text"]),
        metadata={"note": "Capabilities depend on routed model"},
    ))

    # Built-in tools
    registry.register_tool(ToolProfile(
        tool_id="stable-diffusion-xl",
        display_name="Stable Diffusion XL",
        capabilities=frozenset([ToolCapability.IMAGE_GENERATION_TOOL, ToolCapability.IMAGE_EDITING_TOOL]),
        requires_approval=True,
        config_schema={"model": "string", "steps": "integer", "cfg_scale": "number"},
        metadata={"engine": "diffusers", "local": True},
    ))

    registry.register_tool(ToolProfile(
        tool_id="flux",
        display_name="FLUX.1",
        capabilities=frozenset([ToolCapability.IMAGE_GENERATION_TOOL]),
        requires_approval=True,
        config_schema={"model": "string", "steps": "integer", "guidance": "number"},
        metadata={"engine": "diffusers", "local": True},
    ))

    registry.register_tool(ToolProfile(
        tool_id="ffmpeg",
        display_name="FFmpeg Video Processing",
        capabilities=frozenset([ToolCapability.VIDEO_PROCESSING_TOOL, ToolCapability.AUDIO_PROCESSING_TOOL]),
        requires_approval=True,
        config_schema={"input": "string", "output": "string", "filters": "array"},
        metadata={"engine": "ffmpeg", "local": True},
    ))

    registry.register_tool(ToolProfile(
        tool_id="python-executor",
        display_name="Python Code Execution",
        capabilities=frozenset([ToolCapability.CODE_EXECUTION, ToolCapability.FILE_SYSTEM]),
        requires_approval=True,
        config_schema={"script": "string", "timeout": "integer"},
        metadata={"engine": "subprocess", "isolated": True},
    ))

    registry.register_tool(ToolProfile(
        tool_id="web-search",
        display_name="Web Search",
        capabilities=frozenset([ToolCapability.WEB_SEARCH]),
        requires_approval=False,
        config_schema={"query": "string", "max_results": "integer"},
        metadata={"engine": "serpapi", "remote": True},
    ))

    return registry


DEFAULT_REGISTRY = create_default_registry()
