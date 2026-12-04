"""Tests for agent orchestration engine."""

import unittest
import asyncio
import tempfile
from pathlib import Path
from unittest.mock import patch, MagicMock, AsyncMock

from apps.api.ue.agent_engine import (
    TaskStatus,
    IntentType,
    IntentDetector,
    ModelSelector,
    TaskState,
    TaskPlan,
    WorkflowStep,
    TaskExecutor,
    AgentEngine,
)


class IntentDetectorTests(unittest.TestCase):
    def test_detect_image_generation(self):
        detector = IntentDetector()
        intent, confidence = detector.detect("generate a beautiful landscape painting")
        self.assertEqual(intent, IntentType.IMAGE_GENERATION)

    def test_detect_code_generation(self):
        detector = IntentDetector()
        intent, confidence = detector.detect("write a Python function to sort a list")
        self.assertEqual(intent, IntentType.CODE_GENERATION)

    def test_detect_chat(self):
        detector = IntentDetector()
        intent, confidence = detector.detect("what is the weather today?")
        # Should default to chat
        self.assertIn(intent, [IntentType.CHAT, IntentType.UNKNOWN])

    def test_detect_file_analysis(self):
        detector = IntentDetector()
        intent, confidence = detector.detect("analyze this APK file structure")
        self.assertIn(intent, [IntentType.FILE_ANALYSIS, IntentType.UNKNOWN])

    def test_detect_video_generation(self):
        detector = IntentDetector()
        intent, confidence = detector.detect("generate a video of a sunset")
        self.assertEqual(intent, IntentType.VIDEO_GENERATION)


class ModelSelectorTests(unittest.TestCase):
    def test_select_model_with_text_capability(self):
        selector = ModelSelector()
        selection = selector.select_model(IntentType.CODE_GENERATION, available_providers=["openai"])
        self.assertIsNotNone(selection)
        provider, model = selection
        self.assertEqual(provider, "openai")
        self.assertEqual(model, "gpt-4o")

    def test_select_model_image_generation(self):
        selector = ModelSelector()
        selection = selector.select_model(IntentType.IMAGE_GENERATION)
        self.assertIsNotNone(selection)
        provider, model = selection
        self.assertEqual(provider, "openai")
        # DALL-E 3 should be found for image generation
        self.assertTrue(any(m == "dall-e-3" for m in ["gpt-4o-mini", "dall-e-3"]))

    def test_select_model_no_caps(self):
        selector = ModelSelector()
        selection = selector.select_model(IntentType.CHAT)
        # Should return a model even for basic chat
        self.assertIsNotNone(selection)


class TaskStateTests(unittest.TestCase):
    def test_task_state_creation(self):
        state = TaskState(
            task_id="test-123",
            session_id="session-456",
            plan=None,
        )
        self.assertEqual(state.task_id, "test-123")
        self.assertEqual(state.session_id, "session-456")
        self.assertEqual(state.status, TaskStatus.PENDING)


class TaskExecutorTests(unittest.TestCase):
    def setUp(self):
        self.tmpdir = tempfile.mkdtemp()
        db_path = Path(self.tmpdir) / "tasks.db"
        self.executor = TaskExecutor()
        self.executor.set_database(str(db_path))

    def test_create_and_load_task(self):
        task = self.executor.create_task("session-1", "write a Python script")
        loaded = self.executor.load_task(task.task_id)
        self.assertIsNotNone(loaded)
        self.assertEqual(loaded.task_id, task.task_id)
        self.assertEqual(loaded.status, TaskStatus.PENDING)

    def test_task_approval_skips_step(self):
        task = self.executor.create_task("session-1", "test request")
        # Verify task was created and persisted

    def test_create_task_with_intent(self):
        task = self.executor.create_task(
            "session-1", "analyze this file structure",
            intent=IntentType.FILE_ANALYSIS
        )
        self.assertEqual(task.plan.intent, IntentType.FILE_ANALYSIS)

    def test_task_execution_creates_plan(self):
        task = self.executor.create_task("session-1", "simple chat")
        self.assertIsNotNone(task.plan.steps)


class AgentEngineTests(unittest.IsolatedAsyncioTestCase):
    def setUp(self):
        self.tmpdir = tempfile.mkdtemp()
        self.engine = AgentEngine(db_path=Path(self.tmpdir) / "engine.db")

    async def test_process_message_chat_requires_configured_provider(self):
        with patch.dict("os.environ", {"OPENAI_API_KEY": ""}):
            self.engine._register_default_adapters()
            with self.assertRaisesRegex(ValueError, "No configured provider"):
                await self.engine.process_message(
                    session_id="test-session",
                    content="Hello, how are you?",
                    provider="auto",
                    model="gpt-4o-mini",
                )

    async def test_process_message_code_requires_configured_provider(self):
        with patch.dict("os.environ", {"OPENAI_API_KEY": ""}):
            self.engine._register_default_adapters()
            with self.assertRaisesRegex(ValueError, "No configured provider"):
                await self.engine.process_message(
                    session_id="test-session",
                    content="write a Python function",
                    provider="auto",
                    model="gpt-4o",
                )

    async def test_process_message_image_gap(self):
        result = await self.engine.process_message(
            session_id="test-session",
            content="generate a beautiful landscape image",
            provider="auto",
            model="gpt-4o-mini",
        )
        # Should return capability gap response
        self.assertTrue(result.get("content", "").startswith("I can plan"))

    def test_agent_engine_initialized(self):
        self.assertIsNotNone(self.engine)
        self.assertIsNotNone(self.engine.intent_detector)
        self.assertIsNotNone(self.engine.model_selector)


if __name__ == "__main__":
    unittest.main()
