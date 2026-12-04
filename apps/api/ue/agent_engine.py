"""AI Agent orchestration engine.

Handles: agent orchestration, intent detection, task planning, model selection,
tool registry, workflow execution, provider adapters, task state management,
retry and recovery, structured outputs.
"""

from __future__ import annotations

import asyncio
import json
import re
import time
import uuid
from dataclasses import dataclass, field, asdict
from datetime import datetime, timezone
from enum import Enum
from typing import Any
import sqlite3
import threading
import logging
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path
import os
import httpx

from .capabilities import (
    ModelCapability,
    ToolCapability,
    CapabilityRegistry,
    ModelProfile,
    ToolProfile,
    DEFAULT_REGISTRY,
)
from .provider_adapters import (
    ProviderAdapter,
    ProviderAdapterRegistry,
    ProviderError,
    ProviderErrorType,
    get_adapter,
    OpenAIAdapter,
    AnthropicAdapter,
    GeminiAdapter,
    DeepSeekAdapter,
    OpenRouterAdapter,
)

logger = logging.getLogger(__name__)


class TaskStatus(str, Enum):
    """Task lifecycle states."""
    PENDING = "pending"
    IN_PROGRESS = "in_progress"
    WAITING_APPROVAL = "waiting_approval"
    COMPLETED = "completed"
    FAILED = "failed"
    CANCELLED = "cancelled"


class IntentType(str, Enum):
    """Detected user intent categories."""
    CHAT = "chat"
    CODE_GENERATION = "code_generation"
    CODE_REVIEW = "code_review"
    IMAGE_GENERATION = "image_generation"
    IMAGE_EDITING = "image_editing"
    IMAGE_UNDERSTANDING = "image_understanding"
    VIDEO_GENERATION = "video_generation"
    VIDEO_UNDERSTANDING = "video_understanding"
    AUDIO_PROCESSING = "audio_processing"
    RESEARCH = "research"
    FILE_ANALYSIS = "file_analysis"
    EXECUTION = "execution"
    WORKSPACE_MANAGEMENT = "workspace_management"
    UNKNOWN = "unknown"


class WorkflowStepStatus(str, Enum):
    """Individual workflow step states."""
    PENDING = "pending"
    IN_PROGRESS = "in_progress"
    COMPLETED = "completed"
    FAILED = "failed"
    SKIPPED = "skipped"
    WAITING_APPROVAL = "waiting_approval"


@dataclass
class TaskPlan:
    """A structured plan for completing a user request."""
    task_id: str
    intent: IntentType
    description: str
    steps: list[WorkflowStep] = field(default_factory=list)
    required_capabilities: list[ModelCapability] = field(default_factory=list)
    required_tools: list[ToolCapability] = field(default_factory=list)
    estimated_tokens: int = 0
    created_at: str = field(default_factory=lambda: datetime.now(timezone.utc).isoformat())
    metadata: dict[str, Any] = field(default_factory=dict)

    def to_dict(self) -> dict[str, Any]:
        return {
            "task_id": self.task_id,
            "intent": self.intent.value,
            "description": self.description,
            "steps": [s.to_dict() for s in self.steps],
            "required_capabilities": [c.value for c in self.required_capabilities],
            "required_tools": [t.value for t in self.required_tools],
            "estimated_tokens": self.estimated_tokens,
            "created_at": self.created_at,
            "metadata": self.metadata,
        }


@dataclass
class WorkflowStep:
    """A single step in a task execution plan."""
    step_id: str
    name: str
    description: str
    status: WorkflowStepStatus = WorkflowStepStatus.PENDING
    model_id: str | None = None
    provider_id: str | None = None
    tool_id: str | None = None
    input_data: dict[str, Any] = field(default_factory=dict)
    output_data: dict[str, Any] = field(default_factory=dict)
    error: str | None = None
    started_at: str | None = None
    completed_at: str | None = None
    retry_count: int = 0
    max_retries: int = 3

    def to_dict(self) -> dict[str, Any]:
        return {
            "step_id": self.step_id,
            "name": self.name,
            "description": self.description,
            "status": self.status.value,
            "model_id": self.model_id,
            "provider_id": self.provider_id,
            "tool_id": self.tool_id,
            "input_data": self.input_data,
            "output_data": self.output_data,
            "error": self.error,
            "started_at": self.started_at,
            "completed_at": self.completed_at,
            "retry_count": self.retry_count,
            "max_retries": self.max_retries,
        }


@dataclass
class TaskState:
    """Persistent task state for tracking and recovery."""
    task_id: str
    session_id: str
    plan: TaskPlan
    status: TaskStatus = TaskStatus.PENDING
    current_step: int = 0
    created_at: str = field(default_factory=lambda: datetime.now(timezone.utc).isoformat())
    updated_at: str = field(default_factory=lambda: datetime.now(timezone.utc).isoformat())
    completed_at: str | None = None
    error: str | None = None
    result: dict[str, Any] = field(default_factory=dict)

    def to_dict(self) -> dict[str, Any]:
        return {
            "task_id": self.task_id,
            "session_id": self.session_id,
            "plan": self.plan.to_dict(),
            "status": self.status.value,
            "current_step": self.current_step,
            "created_at": self.created_at,
            "updated_at": self.updated_at,
            "completed_at": self.completed_at,
            "error": self.error,
            "result": self.result,
        }


class IntentDetector:
    """Detects user intent from natural language input."""

    INTENT_PATTERNS: dict[IntentType, list[re.Pattern]] = {
        IntentType.IMAGE_GENERATION: [
            re.compile(r"\b(generate|create|make|draw|render|produce)\b.{0,100}\b(image|picture|artwork|illustration|photo|drawing|painting)\b", re.I),
            re.compile(r"\b(image|picture|artwork|illustration|photo|drawing|painting)\b.{0,60}\b(generation|generated|create|make|draw)\b", re.I),
            re.compile(r"\btext.to.image\b", re.I),
        ],
        IntentType.VIDEO_GENERATION: [
            re.compile(r"\b(generate|create|make|render|produce)\b.{0,100}\b(video|clip|animation|movie|footage)\b", re.I),
            re.compile(r"\b(video|clip|animation|movie|footage)\b.{0,60}\b(generation|generated|create|make|render)\b", re.I),
            re.compile(r"\btext.to.video\b", re.I),
        ],
        IntentType.IMAGE_EDITING: [
            re.compile(r"\b(edit|modify|change|alter|transform)\b.{0,100}\b(image|picture|photo)\b", re.I),
            re.compile(r"\b(image|picture|photo)\b.{0,60}\b(edit|modify|change|alter|transform)\b", re.I),
        ],
        IntentType.IMAGE_UNDERSTANDING: [
            re.compile(r"\b(describe|analyze|understand|interpret|explain)\b.{0,100}\b(image|picture|photo|diagram|chart|graph)\b", re.I),
            re.compile(r"\b(image|picture|photo|diagram|chart|graph)\b.{0,60}\b(describe|analyze|understand|interpret|explain)\b", re.I),
        ],
        IntentType.CODE_GENERATION: [
            re.compile(r"\b(write|create|generate|build|implement)\b.{0,100}\b(code|function|class|script|program|app|module|library)\b", re.I),
            re.compile(r"\b(code|function|class|script|program)\b.{0,60}\b(write|create|generate|build|implement)\b", re.I),
        ],
        IntentType.CODE_REVIEW: [
            re.compile(r"\b(review|analyze|check|inspect|audit)\b.{0,100}\b(code|function|class|script|program)\b", re.I),
            re.compile(r"\b(code|function|class|script)\b.{0,60}\b(review|analyze|check|inspect|audit)\b", re.I),
        ],
        IntentType.FILE_ANALYSIS: [
            re.compile(r"\b(analyze|inspect|examine|parse|read)\b.{0,100}\b(file|document|archive|apk|dex|elf)\b", re.I),
            re.compile(r"\b(file|document|archive|apk|dex|elf)\b.{0,60}\b(analyze|inspect|examine|parse|read)\b", re.I),
        ],
        IntentType.RESEARCH: [
            re.compile(r"\b(research|investigate|explore|find|search|look up)\b.{0,100}\b(topic|subject|question|information|facts)\b", re.I),
            re.compile(r"\b(topic|subject|question)\b.{0,60}\b(research|investigate|explore|find|search)\b", re.I),
        ],
        IntentType.EXECUTION: [
            re.compile(r"\b(run|execute|start|launch)\b.{0,100}\b(script|program|code|file)\b", re.I),
            re.compile(r"\b(script|program|code|file)\b.{0,60}\b(run|execute|start|launch)\b", re.I),
        ],
    }

    def detect(self, text: str) -> tuple[IntentType, float]:
        """Detect the primary intent and confidence score (0.0-1.0)."""
        text_lower = text.lower()
        scores: dict[IntentType, int] = {}

        for intent, patterns in self.INTENT_PATTERNS.items():
            score = 0
            for pattern in patterns:
                if pattern.search(text_lower):
                    score += 1
            if score > 0:
                scores[intent] = score

        if not scores:
            return IntentType.CHAT, 0.5

        best_intent = max(scores, key=scores.get)
        total_matches = sum(scores.values())
        confidence = scores[best_intent] / max(total_matches, 1)

        return best_intent, min(confidence, 1.0)


class ModelSelector:
    """Selects the best model for a given task based on capabilities."""

    def __init__(self, registry: CapabilityRegistry | None = None) -> None:
        self.registry = registry or DEFAULT_REGISTRY

    def select_model(
        self,
        intent: IntentType,
        required_capabilities: list[ModelCapability] | None = None,
        available_providers: list[str] | None = None,
        prefer_cheaper: bool = True,
    ) -> tuple[str, str] | None:
        """Select the best (provider_id, model_id) for the task.

        Returns None if no suitable model is found.
        """
        if required_capabilities is None:
            required_capabilities = self._capabilities_for_intent(intent)

        models = self.registry.list_models()
        if available_providers is not None:
            models = [m for m in models if m.provider_id in available_providers]

        # Filter models that have all required capabilities
        suitable = []
        for model in models:
            if all(model.has_capability(cap) for cap in required_capabilities):
                suitable.append(model)

        if not suitable:
            return None

        # Prefer cheaper/faster models if requested
        if prefer_cheaper:
            suitable.sort(key=lambda m: (
                m.max_context_tokens or 0,
                m.max_output_tokens or 0,
            ))

        best = suitable[0]
        return (best.provider_id, best.model_id)

    def _capabilities_for_intent(self, intent: IntentType) -> list[ModelCapability]:
        """Map intent to required model capabilities."""
        mapping = {
            IntentType.CHAT: [ModelCapability.TEXT],
            IntentType.CODE_GENERATION: [ModelCapability.CODING],
            IntentType.CODE_REVIEW: [ModelCapability.CODING, ModelCapability.REASONING],
            IntentType.IMAGE_GENERATION: [ModelCapability.IMAGE_GENERATION],
            IntentType.IMAGE_EDITING: [ModelCapability.IMAGE_EDITING],
            IntentType.IMAGE_UNDERSTANDING: [ModelCapability.IMAGE_UNDERSTANDING],
            IntentType.VIDEO_GENERATION: [ModelCapability.VIDEO_GENERATION],
            IntentType.VIDEO_UNDERSTANDING: [ModelCapability.VIDEO_UNDERSTANDING],
            IntentType.AUDIO_PROCESSING: [ModelCapability.AUDIO_UNDERSTANDING],
            IntentType.RESEARCH: [ModelCapability.TEXT, ModelCapability.REASONING],
            IntentType.FILE_ANALYSIS: [ModelCapability.TEXT, ModelCapability.CODING],
            IntentType.EXECUTION: [ModelCapability.CODING],
            IntentType.WORKSPACE_MANAGEMENT: [ModelCapability.TEXT],
        }
        return mapping.get(intent, [ModelCapability.TEXT])


class ToolRegistry:
    """Registry for external tools and execution engines."""

    def __init__(self, registry: CapabilityRegistry | None = None) -> None:
        self.registry = registry or DEFAULT_REGISTRY
        self._executors: dict[str, Any] = {}

    def register_executor(self, tool_id: str, executor: Any) -> None:
        """Register a tool executor function/class."""
        self._executors[tool_id] = executor

    def get_executor(self, tool_id: str) -> Any | None:
        return self._executors.get(tool_id)

    def list_available_tools(self) -> list[ToolProfile]:
        return self.registry.list_tools()

    def find_tools_for_capability(self, capability: ToolCapability) -> list[ToolProfile]:
        return self.registry.find_tools_with_capability(capability)


class TaskExecutor:
    """Executes task plans with retry and recovery."""

    def __init__(
        self,
        provider_registry: ProviderAdapterRegistry | None = None,
        tool_registry: ToolRegistry | None = None,
        model_selector: ModelSelector | None = None,
    ) -> None:
        self.provider_registry = provider_registry or ProviderAdapterRegistry()
        self.tool_registry = tool_registry or ToolRegistry()
        self.model_selector = model_selector or ModelSelector()
        self._db_path: str | None = None
        self._lock = threading.Lock()

    def set_database(self, db_path: str) -> None:
        """Set the SQLite database path for task persistence."""
        self._db_path = db_path
        self._init_task_tables()

    def _init_task_tables(self) -> None:
        """Initialize task-related database tables."""
        if not self._db_path:
            return
        conn = sqlite3.connect(self._db_path)
        try:
            conn.executescript("""
                CREATE TABLE IF NOT EXISTS agent_tasks (
                    task_id TEXT PRIMARY KEY,
                    session_id TEXT NOT NULL,
                    status TEXT NOT NULL,
                    plan_json TEXT NOT NULL,
                    current_step INTEGER DEFAULT 0,
                    created_at TEXT NOT NULL,
                    updated_at TEXT NOT NULL,
                    completed_at TEXT,
                    error TEXT,
                    result_json TEXT
                );
                CREATE TABLE IF NOT EXISTS agent_task_steps (
                    step_id TEXT PRIMARY KEY,
                    task_id TEXT NOT NULL REFERENCES agent_tasks(task_id) ON DELETE CASCADE,
                    step_index INTEGER NOT NULL,
                    name TEXT NOT NULL,
                    status TEXT NOT NULL,
                    input_json TEXT,
                    output_json TEXT,
                    error TEXT,
                    started_at TEXT,
                    completed_at TEXT,
                    retry_count INTEGER DEFAULT 0
                );
                CREATE INDEX IF NOT EXISTS idx_tasks_session ON agent_tasks(session_id);
                CREATE INDEX IF NOT EXISTS idx_tasks_status ON agent_tasks(status);
            """)
            conn.commit()
        finally:
            conn.close()

    def create_task(
        self,
        session_id: str,
        user_input: str,
        intent: IntentType | None = None,
    ) -> TaskState:
        """Create a new task with an execution plan."""
        if intent is None:
            detector = IntentDetector()
            intent, _ = detector.detect(user_input)

        plan = self._build_plan(user_input, intent)
        task = TaskState(
            task_id=str(uuid.uuid4()),
            session_id=session_id,
            plan=plan,
        )

        self._save_task(task)
        return task

    def _build_plan(self, user_input: str, intent: IntentType) -> TaskPlan:
        """Build an execution plan for the given intent."""
        steps: list[WorkflowStep] = []
        required_caps: list[ModelCapability] = []
        required_tools: list[ToolCapability] = []

        if intent == IntentType.IMAGE_GENERATION:
            required_caps = [ModelCapability.IMAGE_GENERATION]
            required_tools = [ToolCapability.IMAGE_GENERATION_TOOL]
            steps = [
                WorkflowStep(
                    step_id=str(uuid.uuid4()),
                    name="Parse image request",
                    description="Extract image generation parameters from user input",
                    model_id="gpt-4o-mini",
                    provider_id="openai",
                ),
                WorkflowStep(
                    step_id=str(uuid.uuid4()),
                    name="Generate image",
                    description="Generate image using connected image generation tool",
                    tool_id="stable-diffusion-xl",
                ),
            ]
        elif intent == IntentType.VIDEO_GENERATION:
            required_caps = [ModelCapability.VIDEO_GENERATION]
            required_tools = [ToolCapability.VIDEO_GENERATION_TOOL]
            steps = [
                WorkflowStep(
                    step_id=str(uuid.uuid4()),
                    name="Parse video request",
                    description="Extract video generation parameters from user input",
                    model_id="gpt-4o-mini",
                    provider_id="openai",
                ),
                WorkflowStep(
                    step_id=str(uuid.uuid4()),
                    name="Generate video",
                    description="Generate video using connected video generation tool",
                    tool_id="runway-gen3",
                ),
            ]
        elif intent == IntentType.CODE_GENERATION:
            required_caps = [ModelCapability.CODING]
            steps = [
                WorkflowStep(
                    step_id=str(uuid.uuid4()),
                    name="Generate code",
                    description="Generate code based on user requirements",
                    model_id="gpt-4o",
                    provider_id="openai",
                ),
            ]
        elif intent == IntentType.FILE_ANALYSIS:
            required_caps = [ModelCapability.TEXT, ModelCapability.CODING]
            steps = [
                WorkflowStep(
                    step_id=str(uuid.uuid4()),
                    name="Analyze file",
                    description="Perform static analysis on the uploaded file",
                    tool_id="file-analyzer",
                ),
            ]
        else:
            # Default chat flow
            required_caps = [ModelCapability.TEXT]
            steps = [
                WorkflowStep(
                    step_id=str(uuid.uuid4()),
                    name="Process request",
                    description="Process user request and generate response",
                    model_id="gpt-4o-mini",
                    provider_id="openai",
                ),
            ]

        return TaskPlan(
            task_id=str(uuid.uuid4()),
            intent=intent,
            description=user_input[:200],
            steps=steps,
            required_capabilities=required_caps,
            required_tools=required_tools,
        )

    def _save_task(self, task: TaskState) -> None:
        """Persist task state to database."""
        if not self._db_path:
            return
        conn = sqlite3.connect(self._db_path)
        try:
            conn.execute(
                """INSERT OR REPLACE INTO agent_tasks
                (task_id, session_id, status, plan_json, current_step, created_at, updated_at, completed_at, error, result_json)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                (
                    task.task_id,
                    task.session_id,
                    task.status.value,
                    json.dumps(task.plan.to_dict()),
                    task.current_step,
                    task.created_at,
                    task.updated_at,
                    task.completed_at,
                    task.error,
                    json.dumps(task.result),
                ),
            )
            # Save steps
            for i, step in enumerate(task.plan.steps):
                conn.execute(
                    """INSERT OR REPLACE INTO agent_task_steps
                    (step_id, task_id, step_index, name, status, input_json, output_json, error, started_at, completed_at, retry_count)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                    (
                        step.step_id,
                        task.task_id,
                        i,
                        step.name,
                        step.status.value,
                        json.dumps(step.input_data),
                        json.dumps(step.output_data),
                        step.error,
                        step.started_at,
                        step.completed_at,
                        step.retry_count,
                    ),
                )
            conn.commit()
        finally:
            conn.close()

    def load_task(self, task_id: str) -> TaskState | None:
        """Load task state from database."""
        if not self._db_path:
            return None
        conn = sqlite3.connect(self._db_path)
        conn.row_factory = sqlite3.Row
        try:
            row = conn.execute(
                "SELECT * FROM agent_tasks WHERE task_id=?", (task_id,)
            ).fetchone()
            if not row:
                return None

            steps = []
            step_rows = conn.execute(
                "SELECT * FROM agent_task_steps WHERE task_id=? ORDER BY step_index",
                (task_id,),
            ).fetchall()
            for sr in step_rows:
                steps.append(WorkflowStep(
                    step_id=sr["step_id"],
                    name=sr["name"],
                    description="",
                    status=WorkflowStepStatus(sr["status"]),
                    input_data=json.loads(sr["input_json"] or "{}"),
                    output_data=json.loads(sr["output_json"] or "{}"),
                    error=sr["error"],
                    started_at=sr["started_at"],
                    completed_at=sr["completed_at"],
                    retry_count=sr["retry_count"],
                ))

            plan = TaskPlan(
                task_id=row["task_id"],
                intent=IntentType(json.loads(row["plan_json"]).get("intent", "chat")),
                description=json.loads(row["plan_json"]).get("description", ""),
                steps=steps,
            )

            return TaskState(
                task_id=row["task_id"],
                session_id=row["session_id"],
                plan=plan,
                status=TaskStatus(row["status"]),
                current_step=row["current_step"],
                created_at=row["created_at"],
                updated_at=row["updated_at"],
                completed_at=row["completed_at"],
                error=row["error"],
                result=json.loads(row["result_json"] or "{}"),
            )
        finally:
            conn.close()

    async def execute_task(
        self,
        task: TaskState,
        approval_callback: Any | None = None,
    ) -> TaskState:
        """Execute a task plan with retry and recovery."""
        task.status = TaskStatus.IN_PROGRESS
        task.updated_at = datetime.now(timezone.utc).isoformat()
        self._save_task(task)

        try:
            for i, step in enumerate(task.plan.steps):
                task.current_step = i
                step.status = WorkflowStepStatus.IN_PROGRESS
                step.started_at = datetime.now(timezone.utc).isoformat()
                self._save_task(task)

                # Check if approval is needed
                tool_profile = None
                if step.tool_id:
                    tool_profile = self.tool_registry.registry.get_tool(step.tool_id)
                if tool_profile and tool_profile.requires_approval and approval_callback:
                    step.status = WorkflowStepStatus.WAITING_APPROVAL
                    self._save_task(task)
                    approved = await approval_callback(task, step)
                    if not approved:
                        step.status = WorkflowStepStatus.SKIPPED
                        self._save_task(task)
                        continue

                # Execute step with retry
                result = await self._execute_step_with_retry(step)
                step.output_data = result
                step.status = WorkflowStepStatus.COMPLETED
                step.completed_at = datetime.now(timezone.utc).isoformat()
                self._save_task(task)

            task.status = TaskStatus.COMPLETED
            task.completed_at = datetime.now(timezone.utc).isoformat()
            task.result = {"steps": [s.output_data for s in task.plan.steps]}
        except Exception as exc:
            task.status = TaskStatus.FAILED
            task.error = str(exc)
            logger.exception("Task execution failed: %s", task.task_id)
        finally:
            task.updated_at = datetime.now(timezone.utc).isoformat()
            self._save_task(task)

        return task

    async def _execute_step_with_retry(self, step: WorkflowStep) -> dict[str, Any]:
        """Execute a single step with retry logic."""
        last_error: Exception | None = None

        for attempt in range(step.max_retries + 1):
            try:
                if step.provider_id and step.model_id:
                    # Model-based step
                    adapter = self.provider_registry.get(step.provider_id)
                    if not adapter:
                        raise ValueError(f"No adapter for provider {step.provider_id}")
                    messages = step.input_data.get("messages")
                    if not messages:
                        messages = [{"role": "user", "content": step.input_data.get("content", step.description)}]
                    result = await adapter.chat_completion(model=step.model_id, messages=messages)
                    return result
                elif step.tool_id:
                    # Tool-based step
                    executor = self.tool_registry.get_executor(step.tool_id)
                    if not executor:
                        raise ValueError(f"No executor for tool {step.tool_id}")
                    result = await executor(step.input_data)
                    return result
                else:
                    raise ValueError("Step has neither model nor tool configured")
            except ProviderError as exc:
                last_error = exc
                if exc.error_type in (ProviderErrorType.AUTHENTICATION, ProviderErrorType.AUTHORIZATION):
                    raise
                if attempt < step.max_retries:
                    await asyncio.sleep(2 ** attempt)
                continue
            except Exception as exc:
                last_error = exc
                if attempt < step.max_retries:
                    await asyncio.sleep(2 ** attempt)
                continue

        step.status = WorkflowStepStatus.FAILED
        step.error = str(last_error)
        raise last_error or RuntimeError("Step failed after all retries")


class AgentEngine:
    """Main AI agent orchestration engine.

    Coordinates intent detection, task planning, model selection,
    workflow execution, and provider interactions.
    """

    def __init__(
        self,
        db_path: str | None = None,
        capability_registry: CapabilityRegistry | None = None,
    ) -> None:
        self.capability_registry = capability_registry or DEFAULT_REGISTRY
        self.intent_detector = IntentDetector()
        self.model_selector = ModelSelector(self.capability_registry)
        self.tool_registry = ToolRegistry(self.capability_registry)
        self.provider_registry = ProviderAdapterRegistry()
        self.executor = TaskExecutor(
            provider_registry=self.provider_registry,
            tool_registry=self.tool_registry,
            model_selector=self.model_selector,
        )

        if db_path:
            self.executor.set_database(db_path)

        # Register default adapters
        self._register_default_adapters()

    def _register_default_adapters(self) -> None:
        """Register all known provider adapters."""
        self.provider_registry.register(OpenAIAdapter())
        self.provider_registry.register(AnthropicAdapter())
        self.provider_registry.register(GeminiAdapter())
        self.provider_registry.register(DeepSeekAdapter())
        self.provider_registry.register(OpenRouterAdapter())

    async def process_message(
        self,
        session_id: str,
        content: str,
        provider: str = "auto",
        model: str = "gpt-4o-mini",
        history: list[dict[str, str]] | None = None,
    ) -> dict[str, Any]:
        """Process a user message and return the agent response.

        This is the main entry point for the AI agent.
        """
        # Detect intent
        intent, confidence = self.intent_detector.detect(content)

        # Check for capability gaps
        if intent in (IntentType.IMAGE_GENERATION, IntentType.VIDEO_GENERATION):
            return self._capability_gap_response(intent, content)

        # Select model if auto
        if provider == "auto":
            configured_provider_ids = [adapter.provider_id() for adapter in self.provider_registry.get_configured()]
            selection = self.model_selector.select_model(intent, available_providers=configured_provider_ids)
            if selection:
                provider, model = selection
            else:
                raise ValueError(
                    "No configured provider supports this request. Add a provider API key in the server environment, then retry."
                )

        # Get adapter
        adapter = self.provider_registry.get(provider)
        if not adapter:
            raise ValueError(f"No adapter for provider: {provider}")

        if not adapter.api_key:
            raise ValueError(f"{provider} is not configured. Set the appropriate environment variable.")

        # Create and execute task
        task = self.executor.create_task(session_id, content, intent)
        safe_history = [
            {"role": turn["role"], "content": turn["content"][:100_000]}
            for turn in (history or [])[-40:]
            if isinstance(turn, dict)
            and turn.get("role") in {"user", "assistant"}
            and isinstance(turn.get("content"), str)
        ]
        if not safe_history or safe_history[-1]["role"] != "user" or safe_history[-1]["content"] != content:
            safe_history.append({"role": "user", "content": content})
        for step in task.plan.steps:
            if step.provider_id:
                step.description = content[:100_000]
                step.input_data["messages"] = safe_history

        # For simple chat, execute directly
        if intent == IntentType.CHAT and len(task.plan.steps) == 1:
            step = task.plan.steps[0]
            step.provider_id = provider
            step.model_id = model
            try:
                result = await self.executor._execute_step_with_retry(step)
                return {
                    "role": "assistant",
                    "content": result.get("content", ""),
                    "provider": provider,
                    "model": model,
                    "intent": intent.value,
                    "task_id": task.task_id,
                }
            except Exception as exc:
                return {
                    "role": "assistant",
                    "content": f"Error processing request: {exc}",
                    "provider": "error",
                    "model": "none",
                    "intent": intent.value,
                    "error": str(exc),
                    "task_id": task.task_id,
                }
        else:
            # Execute full task plan
            result = await self.executor.execute_task(task)
            return {
                "role": "assistant",
                "content": self._format_task_result(result),
                "provider": provider,
                "model": model,
                "intent": intent.value,
                "task_id": task.task_id,
                "task_status": result.status.value,
            }

    def _capability_gap_response(self, intent: IntentType, content: str) -> dict[str, Any]:
        """Generate response when required capability is not available."""
        medium = "image" if intent == IntentType.IMAGE_GENERATION else "video"
        return {
            "role": "assistant",
            "content": (
                f"I can plan a {medium} workflow, but no {medium}-generation engine "
                f"is connected in this workspace yet. The available adapters currently "
                f"return text only, so I have not claimed or created a {medium}. "
                f"Connect a compatible generation provider or tool to run this request."
            ),
            "provider": "agent",
            "model": "capability-resolver",
            "intent": intent.value,
            "capability_gap": True,
        }

    def _format_task_result(self, task: TaskState) -> str:
        """Format task result for display."""
        if task.status == TaskStatus.COMPLETED:
            parts = ["Task completed successfully."]
            for step in task.plan.steps:
                if step.output_data:
                    content = step.output_data.get("content", "")
                    if content:
                        parts.append(content)
            return "\n\n".join(parts)
        elif task.status == TaskStatus.FAILED:
            return f"Task failed: {task.error}"
        else:
            return f"Task status: {task.status.value}"

    def get_task(self, task_id: str) -> TaskState | None:
        """Get task by ID."""
        return self.executor.load_task(task_id)

    def list_tasks(self, session_id: str) -> list[TaskState]:
        """List all tasks for a session."""
        if not self.executor._db_path:
            return []
        conn = sqlite3.connect(self.executor._db_path)
        conn.row_factory = sqlite3.Row
        try:
            rows = conn.execute(
                "SELECT task_id FROM agent_tasks WHERE session_id=? ORDER BY created_at DESC",
                (session_id,),
            ).fetchall()
            tasks = []
            for row in rows:
                task = self.executor.load_task(row["task_id"])
                if task:
                    tasks.append(task)
            return tasks
        finally:
            conn.close()
