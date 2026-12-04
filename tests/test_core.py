import base64
import io
import json
import sqlite3
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest.mock import patch

from apps.api.ue import core


class CoreTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name) / "workspace"
        self.db = self.root / "test.sqlite3"
        self.patches = [patch.object(core, "ROOT", self.root), patch.object(core, "DB", self.db)]
        for p in self.patches: p.start()

    def tearDown(self):
        for p in reversed(self.patches): p.stop()
        self.tmp.cleanup()

    def test_create_real_project_and_record_event(self):
        project = core.create_project("sample-tool")
        self.assertTrue((Path(project["path"]) / "main.py").is_file())
        self.assertEqual(len(core.list_projects()), 1)
        with core.db() as conn: self.assertEqual(conn.execute("select kind from events").fetchone()[0], "project.created")

    def test_archive_analysis_records_manifest_and_hash(self):
        buf = io.BytesIO()
        with zipfile.ZipFile(buf, "w") as z: z.writestr("AndroidManifest.xml", "manifest"); z.writestr("classes.dex", b"dex")
        result = core.analyze_file("app.apk", buf.getvalue())
        self.assertEqual(result["dex_files"], ["classes.dex"])
        self.assertEqual(result["archive"]["entries"], 2)
        self.assertEqual(len(result["sha256"]), 64)

    def test_python_validation_reports_syntax(self):
        self.assertTrue(core.validate_python("def f(): return 1")["valid"])
        self.assertFalse(core.validate_python("def f(:")["valid"])

    def test_execution_requires_approval_and_captures_real_output(self):
        project = core.create_project("runme")
        (Path(project["path"]) / "main.py").write_text('print("actual output")\n')
        with self.assertRaises(PermissionError): core.execute_python(project["id"], "main.py", False)
        result = core.execute_python(project["id"], "main.py", True)
        self.assertEqual(result["returncode"], 0)
        self.assertEqual(result["stdout"].strip(), "actual output")

    def test_reject_path_escape(self):
        project = core.create_project("safe")
        with self.assertRaises(ValueError): core.execute_python(project["id"], "../outside.py", True)

    def test_database_context_closes_connection(self):
        with core.db() as conn:
            conn.execute("SELECT 1")
        with self.assertRaises(sqlite3.ProgrammingError):
            conn.execute("SELECT 1")


if __name__ == "__main__": unittest.main()
