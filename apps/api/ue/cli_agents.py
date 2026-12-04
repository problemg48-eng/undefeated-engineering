"""Provider-independent, capability-gated adapters for official coding CLIs.

This module never installs an agent or invokes a shell. Unsupported platforms,
missing binaries, and CLIs without a documented sandboxed headless mode stay
unavailable instead of being emulated.
"""
from __future__ import annotations

import asyncio
import os
import platform
import shutil
import signal
import sys
import threading
import time
import uuid
from dataclasses import dataclass
from pathlib import Path
from typing import AsyncIterator

from . import core


@dataclass(frozen=True)
class AgentSpec:
    id: str
    name: str
    executable: str | None
    version_args: tuple[str, ...]
    install_source: str
    install_method: str
    official_docs: str
    auth_env: tuple[str, ...] = ()
    sandbox: str | None = None
    runnable: bool = False
    platform_note: str = "Desktop Linux/macOS/Windows; Android/Termux is not an officially listed target."


SPECS: tuple[AgentSpec, ...] = (
    AgentSpec("deepseek", "DeepSeek", None, (), "https://www.deepseek.com/en/download/", "Desktop app only; no official standalone CLI located", "https://www.deepseek.com/en/download/", ("DEEPSEEK_API_KEY",), platform_note="DeepSeek Harness is listed for macOS and Windows; API access is a separate integration."),
    AgentSpec("antigravity", "Google Antigravity CLI", "agy", ("--version",), "https://antigravity.google/docs/getting-started?tab=cli", "Official install script", "https://antigravity.google/docs/cli/reference", ("GEMINI_API_KEY",), "agy-terminal-sandbox", False, "Desktop CLI documented; sandbox mode is not treated as a read-only policy. Android/Termux is unsupported."),
    AgentSpec("kimi_code", "Moonshot Kimi Code CLI", "kimi", ("--version",), "https://moonshotai.github.io/kimi-code/en/guides/getting-started.html", "Official installer or npm package", "https://moonshotai.github.io/kimi-code/en/guides/getting-started.html", ("MOONSHOT_API_KEY",), platform_note="Official docs list macOS/Linux/Windows and Node.js; Android/Termux is not listed."),
    AgentSpec("claude_code", "Anthropic Claude Code", "claude", ("--version",), "https://code.claude.com/docs/en/setup", "Official native installer, Homebrew, WinGet, or Linux packages", "https://code.claude.com/docs/en/setup", ("ANTHROPIC_API_KEY",), platform_note="Official OS list is macOS, Windows, Ubuntu, Debian, and Alpine; Android/Termux is not listed."),
    AgentSpec("codex", "OpenAI Codex CLI", "codex", ("--version",), "https://learn.chatgpt.com/docs/codex/cli", "Official installer, npm, or Homebrew", "https://learn.chatgpt.com/docs/codex/cli", ("OPENAI_API_KEY",), "codex-read-only-sandbox", True, "Official install targets macOS/Linux/Windows; Android/Termux is not listed."),
    AgentSpec("grok_build", "xAI Grok Build CLI", "grok", ("version",), "https://docs.grok.com/build/overview", "Official installer", "https://docs.grok.com/build/overview", ("XAI_API_KEY",), "grok-strict-sandbox", False, "Strict sandbox is not treated as a read-only policy. Requires macOS or glibc Linux x86_64/arm64; Android Bionic and musl are explicitly unsupported."),
    AgentSpec("gemini_cli", "Google Gemini CLI", "gemini", ("--version",), "https://github.com/google-gemini/gemini-cli/blob/main/docs/get-started/installation.mdx", "Official npm package, Homebrew, MacPorts, or Anaconda", "https://github.com/google-gemini/gemini-cli/blob/main/docs/cli/sandbox.md", ("GEMINI_API_KEY",), "gemini-container-sandbox", False, "Container sandbox is not treated as a read-only policy. Official recommended targets are Ubuntu, macOS, and Windows; Android/Termux is not listed."),
)


@dataclass(frozen=True)
class AgentStatus:
    agent_id: str
    name: str
    available: bool
    installation: str
    version: str | None
    authentication: str
    credential_environment_present: bool
    can_execute_sandboxed_readonly: bool
    reason: str | None
    install_source: str
    install_method: str
    official_docs: str
    platform_note: str

    def to_dict(self) -> dict:
        return self.__dict__.copy()


def is_android_runtime() -> bool:
    return bool(getattr(sys, "getandroidapilevel", lambda: None)()) or (
        platform.system() == "Linux" and Path("/system/bin").exists()
    )


def supports_sandboxed_cli_host() -> bool:
    if is_android_runtime() or platform.system() != "Linux":
        return False
    if platform.machine().lower() not in {"x86_64", "amd64", "aarch64", "arm64"}:
        return False
    libc_name, libc_version = platform.libc_ver()
    if libc_name.lower() != "glibc":
        return False
    try:
        major, minor = (int(part) for part in libc_version.split(".")[:2])
        return (major, minor) >= (2, 28)
    except (ValueError, TypeError):
        return False


def detect_agent(spec: AgentSpec, *, android: bool | None = None) -> AgentStatus:
    android = is_android_runtime() if android is None else android
    if spec.executable is None:
        return AgentStatus(spec.id, spec.name, False, "not_available", None, "not_applicable", False, False,
                           "No official standalone CLI distribution was found; API integrations are separate.",
                           spec.install_source, spec.install_method, spec.official_docs, spec.platform_note)
    executable = shutil.which(spec.executable)
    if not executable:
        return AgentStatus(spec.id, spec.name, False, "not_installed", None, "unknown", False, False,
                           f"{spec.executable} was not found on PATH.", spec.install_source, spec.install_method,
                           spec.official_docs, spec.platform_note)
    if android:
        return AgentStatus(spec.id, spec.name, True, "installed_platform_unsupported", None, "unknown", False, False,
                           "The CLI is present, but its vendor documentation does not list Android/Termux support.",
                           spec.install_source, spec.install_method, spec.official_docs, spec.platform_note)
    try:
        result = asyncio.run(_capture_version(executable, spec.version_args))
        version = result.strip().splitlines()[0][:160] if result.strip() else None
    except Exception:
        version = None
    env_present = any(bool(os.environ.get(key)) for key in spec.auth_env)
    host_supported = supports_sandboxed_cli_host()
    can_execute = bool(spec.runnable and host_supported)
    if not host_supported:
        reason = "Read-only CLI execution requires a supported glibc Linux host; installed CLI is inventory-only here."
    elif env_present:
        reason = "A credential environment variable is present; authentication is not verified."
    else:
        reason = "Authentication is not verified; environment variables are only hints and saved OAuth sessions are not inspected."
    return AgentStatus(spec.id, spec.name, True, "installed" if version else "installed_version_unverified",
                       version, "unknown", env_present, can_execute,
                       reason,
                       spec.install_source, spec.install_method, spec.official_docs, spec.platform_note)


async def _capture_version(executable: str, args: tuple[str, ...]) -> str:
    proc = await asyncio.create_subprocess_exec(executable, *args, stdout=asyncio.subprocess.PIPE,
                                                stderr=asyncio.subprocess.STDOUT)
    try:
        output, _ = await asyncio.wait_for(proc.communicate(), timeout=4)
    except asyncio.TimeoutError:
        proc.kill()
        await proc.wait()
        raise TimeoutError("version command timed out")
    if proc.returncode != 0:
        raise RuntimeError("version command failed")
    return output.decode("utf-8", errors="replace")


class AgentOrchestrator:
    """Runs only vendor-documented headless adapters with their native sandbox enabled."""

    def __init__(self, android: bool | None = None):
        self.android = is_android_runtime() if android is None else android
        self._active: dict[str, threading.Event] = {}

    def inventory(self) -> list[dict]:
        return [detect_agent(spec, android=self.android).to_dict() for spec in SPECS]

    async def run_parallel(
        self,
        agent_ids: list[str],
        workspace: str,
        prompt: str,
        *,
        approved: bool,
        timeout_seconds: int = 600,
    ) -> AsyncIterator[dict]:
        """Stream timeline and output events from explicitly approved read-only runs."""
        if not approved:
            raise PermissionError("Explicit task approval is required before starting a CLI agent.")
        if self.android:
            raise RuntimeError("CLI execution is disabled on Android/Termux: these vendors do not document Android support.")
        if not supports_sandboxed_cli_host():
            raise RuntimeError("CLI task execution requires a supported glibc Linux host and the agent's native sandbox.")
        if not prompt.strip() or len(prompt) > 20_000:
            raise ValueError("Prompt must contain 1–20,000 characters.")
        root = core.inside_root(Path(workspace))
        if not root.is_dir():
            raise ValueError("Workspace must be an existing directory inside UE_WORKSPACE.")
        selected = [next((item for item in SPECS if item.id == agent_id), None) for agent_id in dict.fromkeys(agent_ids)]
        if len(selected) > 3:
            raise ValueError("A single parallel task is limited to three CLI agents.")
        if not selected or any(item is None for item in selected):
            raise ValueError("Select one or more registered agent IDs.")
        if any(not item.runnable for item in selected):
            blocked = [item.name for item in selected if not item.runnable]
            raise RuntimeError("No verified sandboxed headless execution adapter: " + ", ".join(blocked))
        task_id = str(uuid.uuid4())
        context = f"Read-only analysis request. Do not modify files or execute destructive operations.\n\n{prompt.strip()}"
        yield {"type": "task_started", "task_id": task_id, "agent_ids": [s.id for s in selected], "timestamp": time.time()}
        queue: asyncio.Queue = asyncio.Queue(maxsize=512)
        async def pump_agent(spec: AgentSpec) -> None:
            try:
                async for event in self._run_one(task_id, spec, root, context, timeout_seconds):
                    await queue.put(event)
            except Exception as exc:
                await queue.put({"type": "agent_failed", "agent_id": spec.id, "error": str(exc)[:300], "exit_status": None})
            finally:
                current = asyncio.current_task()
                if current is None or not current.cancelling():
                    await queue.put(None)

        tasks = [asyncio.create_task(pump_agent(spec)) for spec in selected]
        try:
            unfinished = len(tasks)
            while unfinished:
                event = await queue.get()
                if event is None:
                    unfinished -= 1
                else:
                    yield event
            await asyncio.gather(*tasks)
        except (GeneratorExit, asyncio.CancelledError):
            for task in tasks:
                task.cancel()
            await asyncio.gather(*tasks, return_exceptions=True)
            raise
        yield {"type": "task_aggregated", "task_id": task_id, "timestamp": time.time(),
               "note": "Agent outputs are collected independently; agents do not exchange live messages."}

    async def _run_one(self, task_id: str, spec: AgentSpec, workspace: Path, prompt: str, timeout: int) -> AsyncIterator[dict]:
        executable = shutil.which(spec.executable or "")
        if not executable:
            yield {"type": "agent_failed", "agent_id": spec.id, "error": "CLI is not installed.", "exit_status": None}
            return
        argv = self._build_readonly_argv(spec, prompt)
        process = None
        cancellation = threading.Event()
        task_key = task_id + ":" + spec.id
        try:
            process = await asyncio.create_subprocess_exec(
                executable, *argv, cwd=str(workspace),
                stdout=asyncio.subprocess.PIPE, stderr=asyncio.subprocess.PIPE,
                start_new_session=(os.name == "posix"),
            )
            self._active[task_key] = cancellation
            yield {"type": "agent_started", "agent_id": spec.id, "pid": process.pid, "argv": [spec.executable, *argv]}
            output_queue: asyncio.Queue = asyncio.Queue(maxsize=512)
            async def read_stream(name: str, stream) -> None:
                try:
                    while line := await stream.readline():
                        await output_queue.put({"type": "output", "agent_id": spec.id, "stream": name,
                                                "text": line.decode("utf-8", errors="replace")[:8192]})
                finally:
                    await output_queue.put(None)
            readers = [asyncio.create_task(read_stream("stdout", process.stdout)),
                       asyncio.create_task(read_stream("stderr", process.stderr))]
            wait = asyncio.create_task(process.wait())
            deadline = time.monotonic() + max(1, min(timeout, 3600))
            open_streams = len(readers)
            while open_streams or not wait.done():
                if cancellation.is_set():
                    await self._terminate(process)
                    for reader in readers:
                        reader.cancel()
                    await asyncio.gather(*readers, wait, return_exceptions=True)
                    yield {"type": "agent_cancelled", "agent_id": spec.id, "exit_status": process.returncode}
                    return
                if time.monotonic() >= deadline:
                    await self._terminate(process)
                    for reader in readers:
                        reader.cancel()
                    await asyncio.gather(*readers, wait, return_exceptions=True)
                    yield {"type": "agent_failed", "agent_id": spec.id, "error": "Task timed out.", "exit_status": process.returncode}
                    return
                try:
                    event = await asyncio.wait_for(output_queue.get(), timeout=0.1)
                    if event is None:
                        open_streams -= 1
                    else:
                        yield event
                except asyncio.TimeoutError:
                    pass
            await asyncio.gather(*readers, wait, return_exceptions=True)
            yield {"type": "agent_completed" if process.returncode == 0 else "agent_failed",
                   "agent_id": spec.id, "exit_status": process.returncode,
                   "error": None if process.returncode == 0 else "CLI returned a nonzero exit status."}
        except asyncio.CancelledError:
            if process is not None:
                await self._terminate(process)
            raise
        except Exception as exc:
            yield {"type": "agent_failed", "agent_id": spec.id, "error": str(exc)[:300],
                   "exit_status": process.returncode if process else None}
        finally:
            self._active.pop(task_key, None)

    @staticmethod
    def _build_readonly_argv(spec: AgentSpec, prompt: str) -> list[str]:
        if spec.id == "codex":
            return ["exec", "--sandbox", "read-only", "--ask-for-approval", "on-request", "--json", prompt]
        raise RuntimeError("No verified read-only sandboxed execution mode for this agent.")

    async def cancel(self, task_id: str, agent_id: str) -> bool:
        process = self._active.get(task_id + ":" + agent_id)
        if process is None:
            return False
        process.set()
        return True

    @staticmethod
    async def _terminate(process: asyncio.subprocess.Process) -> None:
        if process.returncode is not None:
            return
        try:
            if os.name == "posix":
                os.killpg(process.pid, signal.SIGTERM)
            else:
                process.terminate()
            await asyncio.wait_for(process.wait(), timeout=3)
        except (ProcessLookupError, asyncio.TimeoutError):
            if process.returncode is None:
                process.kill()
                await process.wait()
