"""Local HTTP API and static frontend server.

Extended to support: provider adapters, capability registry, agent orchestration,
universal model capability detection, structured workflow execution.
"""

from __future__ import annotations

import asyncio
import base64
import json
import hmac
import ipaddress
import logging
import mimetypes
import os
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import unquote, urlparse

from . import core
from .capabilities import ModelCapability
from .provider_adapters import ProviderAdapterRegistry
from .agent_engine import (
    AgentEngine,
    IntentDetector,
    IntentType,
)
from .cli_agents import AgentOrchestrator

WEB = Path(__file__).resolve().parents[2] / "web"

handler_logger = logging.getLogger("ue.handler")
handler_logger.setLevel(logging.WARNING)


class Handler(BaseHTTPRequestHandler):
    """HTTP request handler for the COSMIC AI Toolkit API."""

    server_version = "UE/0.1"

    # Track if agent engine is initialized
    _agent_engine: AgentEngine | None = None
    _cli_orchestrator = AgentOrchestrator()

    # ------------------------------------------------------------------
    # Agent engine setup
    # ------------------------------------------------------------------
    @classmethod
    def ensure_agent_engine(cls) -> AgentEngine:
        if cls._agent_engine is None:
            import threading  # noqa: PLC0415
            if cls._agent_engine is None:
                db_path = str(core.ROOT / "agent-state.db")
                cls._agent_engine = AgentEngine(db_path=str(db_path))
        return cls._agent_engine

    # ------------------------------------------------------------------
    # Response helpers
    # ------------------------------------------------------------------
    def send_json(self, status: int, data: dict):
        body = json.dumps(data, ensure_ascii=False).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def body(self) -> dict:
        length = int(self.headers.get("Content-Length", "0"))
        if length > core.MAX_UPLOAD * 2:
            raise ValueError("Request too large.")
        return json.loads(self.rfile.read(length) or b"{}")

    def agent_authorized(self) -> bool:
        """Protect Android remote-agent endpoints with a configured bearer token."""
        expected = os.environ.get("UE_API_TOKEN", "")
        supplied = self.headers.get("Authorization", "")
        actual = supplied[7:].strip() if supplied.startswith("Bearer ") else ""
        if expected and hmac.compare_digest(actual, expected):
            return True
        if not expected:
            try:
                if ipaddress.ip_address(self.client_address[0]).is_loopback:
                    return True
            except (ValueError, IndexError):
                pass
        self.send_json(401, {"error": "A valid bearer token is required for the remote agent."})
        return False

    def run_async(self, coro):
        """Run an async coroutine synchronously in a new event loop."""
        loop = asyncio.new_event_loop()
        asyncio.set_event_loop(loop)
        try:
            return loop.run_until_complete(coro)
        finally:
            loop.close()

    # ------------------------------------------------------------------
    # GET routes
    # ------------------------------------------------------------------
    def do_GET(self):
        path = urlparse(self.path).path
        if path == "/api/agents/cli":
            if not self.agent_authorized():
                return
            return self.send_json(200, {"agents": self._cli_orchestrator.inventory()})
        if path == "/api/agent/ping":
            if not self.agent_authorized():
                return
            return self.send_json(200, {"agent": "COSMIC Python Agent", "status": "ready"})
        engine = self.ensure_agent_engine()

        if path == "/api/health":
            return self.send_json(200, {"status": "ok", "workspace": str(core.ROOT)})

        if path == "/api/projects":
            return self.send_json(200, {"projects": core.list_projects()})

        if path == "/api/providers":
            registry = engine.provider_registry
            caps = registry.list_capabilities()
            return self.send_json(200, {"providers": caps})

        if path == "/api/providers/openai/test":
            return self.send_json(405, {"error": "Use POST to validate the configured credential."})

        if path == "/api/sessions":
            return self.send_json(200, {"sessions": core.list_sessions()})

        if path.startswith("/api/sessions/"):
            session_id = path.rsplit("/", 1)[-1]
            return self.send_json(200, core.get_session(session_id))

        if path == "/api/events":
            with core.db() as conn:
                rows = conn.execute("SELECT * FROM events ORDER BY id DESC LIMIT 100").fetchall()
            return self.send_json(
                200,
                {"events": [{**dict(r), "detail": json.loads(r["detail"])} for r in rows]},
            )

        # New: capability directory
        if path == "/api/capabilities":
            registry = engine.capability_registry
            return self.send_json(200, {"capabilities": registry.to_dict()})

        if path == "/api/capabilities/models":
            registry = engine.capability_registry
            models = registry.list_models()
            return self.send_json(200, {"models": [m.to_dict() for m in models]})

        # Capability lookup by model: /api/capabilities/models/{provider}/{model}
        if path.startswith("/api/capabilities/models/"):
            remainder = path[len("/api/capabilities/models/"):]
            parts = remainder.split("/")
            if len(parts) == 2:
                provider_id, model_id = parts
                profile = engine.capability_registry.get_model(provider_id, model_id)
                if profile is None:
                    return self.send_json(404, {"error": f"Model {provider_id}:{model_id} not found"})
                return self.send_json(200, profile.to_dict())
            return self.send_json(400, {"error": "Expected /api/capabilities/models/{provider}/{model}"})

        # New: agent intent detection
        if path == "/api/agent/intent":
            detector = IntentDetector()
            return self.send_json(200, {
                "supported_intents": [
                    "chat",
                    "code_generation",
                    "code_review",
                    "image_generation",
                    "image_editing",
                    "image_understanding",
                    "video_generation",
                    "video_understanding",
                    "audio_processing",
                    "research",
                    "file_analysis",
                    "execution",
                    "workspace_management",
                    "unknown",
                ],
            })

        if path == "/api/agent/tools":
            return self.send_json(200, {"tools": [t.to_dict() for t in engine.tool_registry.list_available_tools()]})

        # Serve static web files
        target = (WEB / ("index.html" if path == "/" else unquote(path).lstrip("/"))).resolve()
        if WEB.resolve() not in target.parents and target != WEB.resolve():
            return self.send_json(403, {"error": "Forbidden"})
        if target.is_file():
            data = target.read_bytes()
            self.send_response(200)
            self.send_header("Content-Type", mimetypes.guess_type(target.name)[0] or "application/octet-stream")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)
        else:
            self.send_json(404, {"error": "Not found"})

    # ------------------------------------------------------------------
    # POST routes
    # ------------------------------------------------------------------
    def do_POST(self):
        try:
            path = urlparse(self.path).path
            if path in {"/api/agent/message", "/api/agents/cli/run", "/api/agents/cli/cancel"} and not self.agent_authorized():
                return
            data = self.body()
            engine = self.ensure_agent_engine()

            if path == "/api/projects":
                return self.send_json(
                    201,
                    core.create_project(data.get("name", ""), data.get("kind", "python-cli")),
                )

            if path == "/api/sessions":
                return self.send_json(
                    201,
                    core.create_session(data.get("name", ""), data.get("folder", "My Projects")),
                )

            if path == "/api/providers/openai/test":
                return self.send_json(200, core.test_openai_connection())

            if path == "/api/rea/analyze":
                return self.send_json(
                    200,
                    core.analyze_file(
                        data.get("name", "upload.bin"),
                        base64.b64decode(data.get("content_base64", ""), validate=True),
                    ),
                )

            if path == "/api/code/validate":
                return self.send_json(200, core.validate_python(data.get("source", "")))

            if path == "/api/execution/run":
                return self.send_json(
                    200,
                    core.execute_python(
                        data.get("project_id", ""),
                        data.get("file", ""),
                        data.get("approved") is True,
                    ),
                )

            if path == "/api/oracle/forecast":
                return self.send_json(
                    200,
                    {
                        "topic": data.get("topic", ""),
                        "forecast": None,
                        "confidence": None,
                        "horizon": data.get("horizon", "unspecified"),
                        "evidence": data.get("sources", []),
                        "assumptions": ["No live research connector is configured."],
                        "uncertainty": "No prediction made. Supply verifiable sources or configure a research provider.",
                    },
                )

            # --- Agent endpoints ---

            if path == "/api/agents/cli/run":
                return self.stream_cli_run(data)

            if path == "/api/agents/cli/cancel":
                task_id = str(data.get("task_id", ""))[:80]
                agent_id = str(data.get("agent_id", ""))[:40]
                cancelled = self.run_async(self._cli_orchestrator.cancel(task_id, agent_id))
                return self.send_json(200 if cancelled else 404, {"cancelled": cancelled})

            if path == "/api/agent/message":
                session_id = data.get("session_id", "")
                content = data.get("content", "")
                provider = data.get("provider", "auto")
                model = data.get("model", "gpt-4o-mini")
                history = data.get("messages", [])

                if not session_id or not content:
                    return self.send_json(400, {"error": "session_id and content are required"})

                result = self.run_async(
                    engine.process_message(session_id, content, provider, model, history)
                )
                return self.send_json(200, result)

            if path == "/api/agent/create-task":
                session_id = data.get("session_id", "")
                user_input = data.get("content", "")

                if not session_id or not user_input:
                    return self.send_json(400, {"error": "session_id and content are required"})

                task = engine.executor.create_task(session_id, user_input)
                result = {
                    "task_id": task.task_id,
                    "status": task.status.value,
                    "intent": task.plan.intent.value,
                    "steps": len(task.plan.steps),
                }
                return self.send_json(201, result)

            if path == "/api/agent/task":
                task_id = data.get("task_id", "")
                if not task_id:
                    return self.send_json(400, {"error": "task_id is required"})
                task = engine.get_task(task_id)
                if task is None:
                    return self.send_json(404, {"error": "Task not found"})
                return self.send_json(200, task.to_dict())

            if path == "/api/agent/capability-gap":
                content = data.get("content", "")
                intent_str = data.get("intent", "")

                detector = IntentDetector()
                intent, _confidence = detector.detect(content)
                if intent_str:
                    try:
                        intent = IntentType(intent_str)
                    except ValueError:
                        pass

                result = engine._capability_gap_response(intent, content)
                return self.send_json(200, result)

            if path == "/api/agent/select-model":
                content = data.get("content", "")
                provider_filter = data.get("provider_filter")

                detector = IntentDetector()
                intent, confidence = detector.detect(content)

                selection = engine.model_selector.select_model(
                    intent,
                    available_providers=provider_filter.split(",") if provider_filter else None,
                )

                return self.send_json(
                    200,
                    {
                        "intent": intent.value,
                        "selection": selection,
                        "confidence": confidence,
                    },
                )

            if path == "/api/agent/list-tasks":
                session_id = data.get("session_id", "")
                tasks = engine.list_tasks(session_id)
                return self.send_json(
                    200,
                    {"tasks": [t.to_dict() for t in tasks], "session_id": session_id},
                )

            # --- Generic provider routes ---
            # /api/providers/{provider}/chat   -> chat completion
            # /api/providers/{provider}/models -> model discovery
            if path.startswith("/api/providers/"):
                parts = path.split("/")
                # parts: ['', 'api', 'providers', provider_id, action?]
                if len(parts) >= 4:
                    provider_id = parts[3]
                    adapter = engine.provider_registry.get(provider_id)
                    if adapter is None:
                        return self.send_json(404, {"error": f"Unknown provider: {provider_id}"})

                    if len(parts) == 5:
                        action = parts[4]
                        if action == "models":
                            models = self.run_async(adapter.model_discovery())
                            return self.send_json(200, {"models": models})

                        if action == "chat":
                            model_id = data.get("model", adapter.default_model)
                            content_text = data.get("content", "")
                            if not content_text:
                                return self.send_json(400, {"error": "content is required"})
                            result = self.run_async(
                                adapter.chat_completion(
                                    model_id,
                                    [{"role": "user", "content": content_text}],
                                )
                            )
                            return self.send_json(200, result)

            return self.send_json(404, {"error": "Unknown API route"})

        except PermissionError as exc:
            return self.send_json(403, {"error": str(exc)})
        except (ValueError, KeyError, TypeError) as exc:
            return self.send_json(400, {"error": str(exc)})
        except Exception as exc:  # noqa: BLE001
            handler_logger.error("Unhandled request error: %s", exc, exc_info=True)
            return self.send_json(500, {"error": "Internal server error"})

    def log_message(self, format, *args):
        """Suppress default request logging for cleaner output."""
        pass

    def stream_cli_run(self, data: dict):
        agent_ids = data.get("agent_ids", [])
        if not isinstance(agent_ids, list) or any(not isinstance(item, str) for item in agent_ids):
            return self.send_json(400, {"error": "agent_ids must be an array of registered IDs."})
        loop = None
        try:
            stream = self._cli_orchestrator.run_parallel(
                agent_ids=agent_ids,
                workspace=str(data.get("workspace", "")),
                prompt=str(data.get("prompt", "")),
                approved=data.get("approved") is True,
                timeout_seconds=min(max(int(data.get("timeout_seconds", 600)), 1), 3600),
            )
            loop = asyncio.new_event_loop()
            asyncio.set_event_loop(loop)
            first = loop.run_until_complete(stream.__anext__())
        except PermissionError as exc:
            if loop is not None:
                loop.close()
            return self.send_json(403, {"error": str(exc)})
        except ValueError as exc:
            if loop is not None:
                loop.close()
            return self.send_json(400, {"error": str(exc)})
        except RuntimeError as exc:
            if loop is not None:
                loop.close()
            return self.send_json(409, {"error": str(exc)})
        except Exception as exc:
            if loop is not None:
                loop.close()
            return self.send_json(500, {"error": str(exc)[:300]})

        self.send_response(200)
        self.send_header("Content-Type", "application/x-ndjson; charset=utf-8")
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.end_headers()
        try:
            event = first
            while True:
                self.wfile.write((json.dumps(event, ensure_ascii=False) + "\n").encode())
                self.wfile.flush()
                try:
                    event = loop.run_until_complete(stream.__anext__())
                except StopAsyncIteration:
                    break
        except (BrokenPipeError, ConnectionResetError):
            loop.run_until_complete(stream.aclose())
        finally:
            loop.close()


# ----------------------------------------------------------------------
# Entry point
# ----------------------------------------------------------------------
def main():
    address = os.environ.get("UE_HOST", "127.0.0.1")
    port = int(os.environ.get("UE_PORT", "8000"))
    if address not in {"127.0.0.1", "::1", "localhost"} and not os.environ.get("UE_API_TOKEN"):
        raise SystemExit("UE_API_TOKEN is required when binding the API outside loopback.")
    core.ROOT.mkdir(parents=True, exist_ok=True)

    # Initialize agent engine (sets up adapters, capability registry, etc.)
    engine = Handler.ensure_agent_engine()

    adapter_ids = ", ".join(sorted(engine.provider_registry._adapters.keys()))
    model_count = len(engine.capability_registry._models)
    tool_count = len(engine.capability_registry._tools)

    print(
        f"UE API listening at http://{address}:{port} (workspace: {core.ROOT})",
        flush=True,
    )
    print(f"Provider adapters: {adapter_ids}", flush=True)
    print(
        f"Capability registry: {model_count} models, {tool_count} tools",
        flush=True,
    )

    # Initialize all adapters (load credentials from env)
    engine.provider_registry.initialize()

    # Log capabilities summary
    caps = engine.provider_registry.list_capabilities()
    for provider_id, info in caps.items():
        configured = info.get("configured", False)
        default = info.get("default_model", "unknown")
        print(f"  {provider_id}: default={default}, configured={configured}", flush=True)

    ThreadingHTTPServer((address, port), Handler).serve_forever()


if __name__ == "__main__":
    main()
