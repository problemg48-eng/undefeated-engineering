"""Tests for Universal Model Capability Registry."""

import unittest
import json
import tempfile
from pathlib import Path

from apps.api.ue.capabilities import (
    ModelCapability,
    ToolCapability,
    ModelProfile,
    ToolProfile,
    CapabilityRegistry,
    create_default_registry,
)


class ModelProfileTests(unittest.TestCase):
    def test_profile_has_capability(self):
        profile = ModelProfile(
            model_id="test-model",
            provider_id="test-provider",
            display_name="Test Model",
            capabilities=frozenset([ModelCapability.TEXT, ModelCapability.CODING]),
        )
        self.assertTrue(profile.has_capability(ModelCapability.TEXT))
        self.assertTrue(profile.has_capability(ModelCapability.CODING))
        self.assertFalse(profile.has_capability(ModelCapability.IMAGE_GENERATION))

    def test_profile_to_dict_roundtrip(self):
        profile = ModelProfile(
            model_id="test-model",
            provider_id="test-provider",
            display_name="Test Model",
            capabilities=frozenset([ModelCapability.TEXT]),
            max_context_tokens=4096,
            supports_streaming=True,
        )
        data = profile.to_dict()
        restored = ModelProfile.from_dict(data)
        self.assertEqual(profile.model_id, restored.model_id)
        self.assertEqual(profile.provider_id, restored.provider_id)
        self.assertEqual(profile.capabilities, restored.capabilities)
        self.assertEqual(profile.supports_streaming, restored.supports_streaming)


class ToolProfileTests(unittest.TestCase):
    def test_tool_has_capability(self):
        profile = ToolProfile(
            tool_id="ffmpeg",
            display_name="FFmpeg",
            capabilities=frozenset([ToolCapability.VIDEO_PROCESSING_TOOL]),
        )
        self.assertTrue(profile.has_capability(ToolCapability.VIDEO_PROCESSING_TOOL))
        self.assertFalse(profile.has_capability(ToolCapability.IMAGE_GENERATION_TOOL))


class CapabilityRegistryTests(unittest.TestCase):
    def setUp(self):
        self.registry = CapabilityRegistry()

    def test_register_and_get_model(self):
        profile = ModelProfile(
            model_id="m1", provider_id="p1", display_name="Model 1",
            capabilities=frozenset([ModelCapability.TEXT]),
        )
        self.registry.register_model(profile)
        retrieved = self.registry.get_model("p1", "m1")
        self.assertIsNotNone(retrieved)
        self.assertEqual(retrieved.model_id, "m1")

    def test_list_models_by_provider(self):
        self.registry.register_model(ModelProfile(
            model_id="m1", provider_id="p1", display_name="M1",
            capabilities=frozenset([ModelCapability.TEXT]),
        ))
        self.registry.register_model(ModelProfile(
            model_id="m2", provider_id="p2", display_name="M2",
            capabilities=frozenset([ModelCapability.TEXT]),
        ))
        p1_models = self.registry.list_models("p1")
        self.assertEqual(len(p1_models), 1)
        self.assertEqual(p1_models[0].model_id, "m1")

    def test_find_models_with_capability(self):
        self.registry.register_model(ModelProfile(
            model_id="m1", provider_id="p1", display_name="M1",
            capabilities=frozenset([ModelCapability.CODING]),
        ))
        self.registry.register_model(ModelProfile(
            model_id="m2", provider_id="p2", display_name="M2",
            capabilities=frozenset([ModelCapability.TEXT]),
        ))
        coding_models = self.registry.find_models_with_capability(ModelCapability.CODING)
        self.assertEqual(len(coding_models), 1)

    def test_can_orchestrate_workflow(self):
        # Model without tool calling can't orchestrate
        self.registry.register_model(ModelProfile(
            model_id="m1", provider_id="p1", display_name="M1",
            capabilities=frozenset([ModelCapability.TEXT]),
        ))
        result = self.registry.can_orchestrate_workflow("m1", "p1", [ToolCapability.IMAGE_GENERATION_TOOL])
        self.assertFalse(result["can_orchestrate"])

        # Tool calling is necessary, but an actual compatible tool must also be registered.
        self.registry.register_tool(ToolProfile(
            tool_id="image-engine", display_name="Image Engine",
            capabilities=frozenset([ToolCapability.IMAGE_GENERATION_TOOL]),
        ))

        # Model with tool calling can orchestrate
        self.registry.register_model(ModelProfile(
            model_id="m2", provider_id="p1", display_name="M2",
            capabilities=frozenset([ModelCapability.TEXT, ModelCapability.TOOL_CALLING]),
        ))
        result = self.registry.can_orchestrate_workflow("m2", "p1", [ToolCapability.IMAGE_GENERATION_TOOL])
        self.assertTrue(result["can_orchestrate"])

        # Model without tool calling but requiring no tools can still
        result = self.registry.can_orchestrate_workflow("m1", "p1", [])
        self.assertTrue(result["can_orchestrate"])

    def test_missing_model(self):
        result = self.registry.can_orchestrate_workflow("nonexistent", "p1", [])
        self.assertIn("error", result)

    def test_to_json_roundtrip(self):
        self.registry.register_model(ModelProfile(
            model_id="m1", provider_id="p1", display_name="M1",
            capabilities=frozenset([ModelCapability.TEXT]),
        ))
        json_str = self.registry.to_json()
        restored = CapabilityRegistry.from_json(json_str)
        models = restored.list_models()
        self.assertEqual(len(models), 1)


class DefaultRegistryTests(unittest.TestCase):
    def test_openai_models_registered(self):
        registry = create_default_registry()
        models = registry.list_models("openai")
        self.assertTrue(any(m.model_id == "gpt-4o" for m in models))
        self.assertTrue(any(m.model_id == "dall-e-3" for m in models))

    def test_deepseek_models_registered(self):
        registry = create_default_registry()
        models = registry.list_models("deepseek")
        self.assertTrue(any(m.model_id == "deepseek-chat" for m in models))
        self.assertTrue(any(m.model_id == "deepseek-reasoner" for m in models))

    def test_dall_e_has_image_generation(self):
        registry = create_default_registry()
        dalle = registry.get_model("openai", "dall-e-3")
        self.assertIsNotNone(dalle)
        self.assertTrue(dalle.has_capability(ModelCapability.IMAGE_GENERATION))
        self.assertFalse(dalle.has_capability(ModelCapability.TEXT))

    def test_gemini_has_video_understanding(self):
        registry = create_default_registry()
        gemini = registry.get_model("gemini", "gemini-1.5-pro")
        self.assertIsNotNone(gemini)
        self.assertTrue(gemini.has_capability(ModelCapability.VIDEO_UNDERSTANDING))

    def test_builtin_tools_registered(self):
        registry = create_default_registry()
        tools = registry.list_tools()
        tool_ids = [t.tool_id for t in tools]
        self.assertIn("stable-diffusion-xl", tool_ids)
        self.assertIn("ffmpeg", tool_ids)


if __name__ == "__main__":
    unittest.main()
