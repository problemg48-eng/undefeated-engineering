"""Safety and capability-gating tests for vendor CLI adapters."""
from __future__ import annotations

import asyncio
import unittest
from unittest.mock import patch

from apps.api.ue.cli_agents import AgentOrchestrator, SPECS, detect_agent


class CliAgentTests(unittest.TestCase):
    def test_inventory_does_not_claim_deepseek_cli_exists(self):
        deepseek = next(item for item in detect_agents() if item["agent_id"] == "deepseek")
        self.assertEqual(deepseek["installation"], "not_available")
        self.assertFalse(deepseek["available"])
        self.assertEqual(deepseek["authentication"], "not_applicable")

    def test_installed_cli_on_android_is_inventory_only(self):
        spec = next(item for item in SPECS if item.id == "codex")
        with patch("apps.api.ue.cli_agents.shutil.which", return_value="/bin/codex"):
            status = detect_agent(spec, android=True)
        self.assertEqual(status.installation, "installed_platform_unsupported")
        self.assertFalse(status.can_execute_sandboxed_readonly)
        self.assertEqual(status.authentication, "unknown")

    def test_auth_environment_is_not_reported_as_authenticated(self):
        spec = next(item for item in SPECS if item.id == "codex")
        with patch("apps.api.ue.cli_agents.shutil.which", return_value="/bin/codex"), \
             patch("apps.api.ue.cli_agents._capture_version", new=lambda *_: asyncio.sleep(0, result="codex 1.0")), \
             patch("apps.api.ue.cli_agents.supports_sandboxed_cli_host", return_value=True), \
             patch.dict("os.environ", {"OPENAI_API_KEY": "present"}):
            status = detect_agent(spec, android=False)
        self.assertTrue(status.credential_environment_present)
        self.assertEqual(status.authentication, "unknown")

    def test_prompt_is_one_exec_argument_and_never_shell_interpreted(self):
        spec = next(item for item in SPECS if item.id == "codex")
        prompt = "inspect this; $(touch should-not-run) && echo pwned"
        argv = AgentOrchestrator._build_readonly_argv(spec, prompt)
        self.assertEqual(argv[-1], prompt)
        self.assertEqual(argv.count(prompt), 1)

    def test_unverified_cli_profiles_do_not_get_an_execution_command(self):
        orchestrator = AgentOrchestrator(android=False)
        for agent_id in ("deepseek", "kimi_code", "claude_code"):
            spec = next(item for item in SPECS if item.id == agent_id)
            with self.subTest(agent=agent_id), self.assertRaises(RuntimeError):
                orchestrator._build_readonly_argv(spec, "review only")

    def test_android_task_execution_is_refused_even_with_approval(self):
        async def attempt():
            stream = AgentOrchestrator(android=True).run_parallel(
                ["codex"], "/workspace", "review", approved=True
            )
            return await stream.__anext__()

        with self.assertRaisesRegex(RuntimeError, "disabled on Android/Termux"):
            asyncio.run(attempt())

    def test_explicit_approval_is_required(self):
        async def attempt():
            stream = AgentOrchestrator(android=False).run_parallel(
                ["codex"], "/workspace", "review", approved=False
            )
            return await stream.__anext__()

        with self.assertRaisesRegex(PermissionError, "Explicit task approval"):
            asyncio.run(attempt())


def detect_agents():
    """Use deterministic Android inventory so tests never execute local CLIs."""
    return [detect_agent(spec, android=True).to_dict() for spec in SPECS]


if __name__ == "__main__":
    unittest.main()
