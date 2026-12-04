"""Small, dependency-free core services used by the local API."""
from __future__ import annotations

import ast
import json
import os
import re
import sqlite3
import subprocess
import sys
import time
import uuid
import zipfile
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

ROOT = Path(os.environ.get("UE_WORKSPACE", Path.home() / ".ue-workspace")).resolve()
DB = Path(os.environ.get("UE_DB", ROOT / "ue.sqlite3"))
MAX_UPLOAD = 20 * 1024 * 1024


def now() -> str:
    return datetime.now(timezone.utc).isoformat()


def db() -> sqlite3.Connection:
    DB.parent.mkdir(parents=True, exist_ok=True)
    conn = sqlite3.connect(DB)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA journal_mode=WAL")
    conn.executescript("""
      CREATE TABLE IF NOT EXISTS projects(id TEXT PRIMARY KEY, name TEXT NOT NULL, kind TEXT NOT NULL, path TEXT NOT NULL, created_at TEXT NOT NULL);
      CREATE TABLE IF NOT EXISTS events(id INTEGER PRIMARY KEY, kind TEXT NOT NULL, detail TEXT NOT NULL, created_at TEXT NOT NULL);
    """)
    return conn


def event(kind: str, detail: dict[str, Any]) -> None:
    with db() as conn:
        conn.execute("INSERT INTO events(kind,detail,created_at) VALUES(?,?,?)", (kind, json.dumps(detail), now()))


def safe_name(value: str) -> str:
    name = re.sub(r"[^A-Za-z0-9._-]+", "-", value).strip(".-")[:60]
    if not name or name in {".", ".."}:
        raise ValueError("Provide a project name using letters, numbers, dots, dashes or underscores.")
    return name


def inside_root(path: Path) -> Path:
    resolved = path.resolve()
    if resolved != ROOT and ROOT not in resolved.parents:
        raise ValueError("Path must remain inside the UE workspace.")
    return resolved


def list_projects() -> list[dict[str, Any]]:
    with db() as conn:
        return [dict(row) for row in conn.execute("SELECT * FROM projects ORDER BY created_at DESC")]


def create_project(name: str, kind: str = "python-cli") -> dict[str, Any]:
    name = safe_name(name)
    templates = {
      "python-cli": {"main.py": 'def main():\n    print("Hello from Undefeated Engineering")\n\nif __name__ == "__main__":\n    main()\n', "README.md": f"# {name}\n\nGenerated Python CLI project.\n", ".gitignore": "__pycache__/\n*.py[cod]\n"},
      "web": {"index.html": '<!doctype html>\n<html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>New UE project</title><h1>Project ready</h1>\n', "README.md": f"# {name}\n\nGenerated static web project.\n"},
    }
    if kind not in templates:
        raise ValueError("Supported project templates: python-cli, web.")
    ROOT.mkdir(parents=True, exist_ok=True)
    path = inside_root(ROOT / name)
    path.mkdir(parents=False, exist_ok=False)
    for filename, body in templates[kind].items():
        (path / filename).write_text(body, encoding="utf-8")
    project_id = str(uuid.uuid4())
    with db() as conn:
        conn.execute("INSERT INTO projects VALUES(?,?,?,?,?)", (project_id, name, kind, str(path), now()))
    event("project.created", {"id": project_id, "name": name, "kind": kind})
    return {"id": project_id, "name": name, "kind": kind, "path": str(path), "files": list(templates[kind])}


def analyze_file(name: str, data: bytes) -> dict[str, Any]:
    if len(data) > MAX_UPLOAD:
        raise ValueError("Upload exceeds the 20 MiB limit.")
    suffix = Path(name).suffix.lower()
    kind = {".apk": "Android APK (ZIP container)", ".jar": "Java archive (ZIP container)", ".zip": "ZIP archive", ".dex": "Dalvik executable", ".so": "Native shared library", ".elf": "ELF binary", ".dll": "Windows dynamic library", ".exe": "Windows executable", ".py": "Python source", ".rs": "Rust source", ".c": "C source", ".cpp": "C++ source", ".kt": "Kotlin source", ".java": "Java source", ".xml": "XML resource"}.get(suffix, "Unknown or unclassified file")
    report: dict[str, Any] = {"name": Path(name).name, "size_bytes": len(data), "sha256": __import__("hashlib").sha256(data).hexdigest(), "detected_type": kind, "language": {".py":"Python", ".rs":"Rust", ".c":"C", ".cpp":"C++", ".kt":"Kotlin", ".java":"Java", ".xml":"XML"}.get(suffix), "evidence": [], "limitations": []}
    if zipfile.is_zipfile(__import__("io").BytesIO(data)):
        with zipfile.ZipFile(__import__("io").BytesIO(data)) as archive:
            entries = archive.infolist()
            report["archive"] = {"entries": len(entries), "files": [{"path": e.filename, "size_bytes": e.file_size, "compressed_bytes": e.compress_size} for e in entries[:100] if not e.is_dir()]}
            report["evidence"].append("Archive directory listing read; member contents were not extracted.")
            names = [e.filename for e in entries]
            if "AndroidManifest.xml" in names: report["android_manifest_present"] = True
            if "classes.dex" in names: report["dex_files"] = [n for n in names if re.fullmatch(r"classes\d*\.dex", Path(n).name)]
    elif suffix == ".py":
        try:
            tree = ast.parse(data.decode("utf-8"))
            report["python"] = {"imports": sorted({n.name.split('.')[0] for n in ast.walk(tree) if isinstance(n, ast.Import)} | {n.module.split('.')[0] for n in ast.walk(tree) if isinstance(n, ast.ImportFrom) and n.module}), "definitions": [n.name for n in ast.walk(tree) if isinstance(n, (ast.FunctionDef, ast.ClassDef, ast.AsyncFunctionDef))]}
            report["evidence"].append("Python source parsed with the Python AST parser.")
        except (SyntaxError, UnicodeDecodeError) as exc:
            report["limitations"].append(f"Python source parse failed: {exc}")
    if suffix in {".apk", ".dex", ".so", ".elf", ".dll", ".exe"}:
        report["limitations"].append("This report identifies container/type metadata only; it does not recover original source or perform full disassembly/runtime analysis.")
    event("rea.analyzed", {"name": report["name"], "sha256": report["sha256"], "size_bytes": len(data)})
    return report


def validate_python(source: str) -> dict[str, Any]:
    try:
        tree = ast.parse(source)
        return {"valid": True, "language": "Python", "definitions": [n.name for n in ast.walk(tree) if isinstance(n, (ast.FunctionDef, ast.ClassDef, ast.AsyncFunctionDef))], "imports": sorted({n.name for n in ast.walk(tree) if isinstance(n, ast.Import)}), "errors": []}
    except SyntaxError as exc:
        return {"valid": False, "language": "Python", "definitions": [], "imports": [], "errors": [{"line": exc.lineno, "column": exc.offset, "message": exc.msg}]}


def execute_python(project_id: str, filename: str, approved: bool) -> dict[str, Any]:
    if not approved:
        raise PermissionError("Execution requires approved=true. Review the file before approving it.")
    with db() as conn:
        row = conn.execute("SELECT * FROM projects WHERE id=?", (project_id,)).fetchone()
    if row is None: raise ValueError("Unknown project id.")
    relative = Path(filename)
    if relative.is_absolute() or ".." in relative.parts or relative.suffix != ".py":
        raise ValueError("Only Python files within a project can be run.")
    project = inside_root(Path(row["path"]))
    script = inside_root(project / relative)
    if project not in script.parents or not script.is_file(): raise ValueError("Python file not found inside project.")
    start = time.monotonic()
    try:
        result = subprocess.run([sys.executable, "-I", str(script)], cwd=project, capture_output=True, text=True, timeout=10, env={"PATH": os.environ.get("PATH", ""), "PYTHONIOENCODING": "utf-8"})
        report = {"returncode": result.returncode, "stdout": result.stdout[-10000:], "stderr": result.stderr[-10000:], "duration_seconds": round(time.monotonic()-start, 3), "timed_out": False}
    except subprocess.TimeoutExpired as exc:
        report = {"returncode": None, "stdout": (exc.stdout or b"").decode(errors="replace")[-10000:] if isinstance(exc.stdout, bytes) else (exc.stdout or "")[-10000:], "stderr": (exc.stderr or b"").decode(errors="replace")[-10000:] if isinstance(exc.stderr, bytes) else (exc.stderr or "")[-10000:], "duration_seconds": round(time.monotonic()-start, 3), "timed_out": True}
    event("execution.completed", {"project_id": project_id, "file": relative.as_posix(), **report})
    return report


def providers() -> list[dict[str, Any]]:
    env_map = {"openai":"OPENAI_API_KEY", "anthropic":"ANTHROPIC_API_KEY", "gemini":"GEMINI_API_KEY", "deepseek":"DEEPSEEK_API_KEY", "openrouter":"OPENROUTER_API_KEY"}
    return [{"provider": name, "configured": bool(os.environ.get(key)), "credential_source": f"environment:{key}"} for name, key in env_map.items()] + [{"provider":"custom-openai-compatible", "configured": bool(os.environ.get("UE_OPENAI_BASE_URL") and os.environ.get("UE_CUSTOM_API_KEY")), "credential_source":"environment"}]
