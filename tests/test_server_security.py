"""HTTP boundary tests for the authenticated CLI agent inventory."""
from __future__ import annotations

import json
import os
import threading
import unittest
from http.server import ThreadingHTTPServer
from urllib.error import HTTPError
from urllib.request import Request, urlopen
from unittest.mock import patch

from apps.api.ue.server import Handler


class ServerSecurityTests(unittest.TestCase):
    def setUp(self):
        self.token_patch = patch.dict(os.environ, {"UE_API_TOKEN": "test-token"})
        self.token_patch.start()
        self.server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()
        self.base_url = f"http://127.0.0.1:{self.server.server_port}"

    def tearDown(self):
        self.server.shutdown()
        self.server.server_close()
        self.thread.join(timeout=2)
        self.token_patch.stop()

    def request(self, authorization: str | None):
        headers = {} if authorization is None else {"Authorization": authorization}
        request = Request(f"{self.base_url}/api/agents/cli", headers=headers)
        try:
            with urlopen(request, timeout=3) as response:
                return response.status, json.loads(response.read())
        except HTTPError as error:
            with error:
                return error.code, json.loads(error.read())

    def test_missing_bearer_token_is_rejected(self):
        status, body = self.request(None)
        self.assertEqual(status, 401)
        self.assertIn("error", body)

    def test_invalid_bearer_token_is_rejected(self):
        status, body = self.request("Bearer invalid-token")
        self.assertEqual(status, 401)
        self.assertIn("error", body)

    def test_valid_bearer_token_returns_cli_inventory(self):
        status, body = self.request("Bearer test-token")
        self.assertEqual(status, 200)
        self.assertEqual({item["agent_id"] for item in body["agents"]}, {
            "deepseek", "antigravity", "kimi_code", "claude_code",
            "codex", "grok_build", "gemini_cli",
        })


if __name__ == "__main__":
    unittest.main()
