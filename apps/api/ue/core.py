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
import urllib.request
import urllib.error
import base64
from contextlib import contextmanager
from datetime import datetime, timezone
from pathlib import Path
from typing import Any, Iterator

ROOT = Path(os.environ.get("UE_WORKSPACE", Path.home() / ".ue-workspace")).resolve()
DB = Path(os.environ.get("UE_DB", ROOT / "ue.sqlite3"))
MAX_UPLOAD = 20 * 1024 * 1024


def now() -> str:
    return datetime.now(timezone.utc).isoformat()


@contextmanager
def db() -> Iterator[sqlite3.Connection]:
    DB.parent.mkdir(parents=True, exist_ok=True)
    conn = sqlite3.connect(DB)
    try:
        conn.row_factory = sqlite3.Row
        conn.execute("PRAGMA journal_mode=WAL")
        conn.executescript("""
      CREATE TABLE IF NOT EXISTS projects(id TEXT PRIMARY KEY, name TEXT NOT NULL, kind TEXT NOT NULL, path TEXT NOT NULL, created_at TEXT NOT NULL);
      CREATE TABLE IF NOT EXISTS events(id INTEGER PRIMARY KEY, kind TEXT NOT NULL, detail TEXT NOT NULL, created_at TEXT NOT NULL);
      CREATE TABLE IF NOT EXISTS sessions(id TEXT PRIMARY KEY, name TEXT NOT NULL, folder TEXT NOT NULL DEFAULT 'My Projects', created_at TEXT NOT NULL, updated_at TEXT NOT NULL);
      CREATE TABLE IF NOT EXISTS messages(id TEXT PRIMARY KEY, session_id TEXT NOT NULL REFERENCES sessions(id) ON DELETE CASCADE, role TEXT NOT NULL, content TEXT NOT NULL, provider TEXT, model TEXT, created_at TEXT NOT NULL);
        """)
        yield conn
        conn.commit()
    except BaseException:
        conn.rollback()
        raise
    finally:
        conn.close()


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
    registry = [
      ("openai", "OpenAI", "OPENAI_API_KEY", ["text", "coding"], True),
      ("anthropic", "Anthropic", "ANTHROPIC_API_KEY", ["text", "coding", "vision"], False),
      ("gemini", "Google Gemini", "GEMINI_API_KEY", ["text", "coding", "vision", "image-generation"], False),
      ("deepseek", "DeepSeek", "DEEPSEEK_API_KEY", ["text", "coding"], False),
      ("openrouter", "OpenRouter", "OPENROUTER_API_KEY", ["text", "coding", "vision"], False),
      ("xai", "xAI", "XAI_API_KEY", ["text", "coding", "vision"], False),
      ("mistral", "Mistral", "MISTRAL_API_KEY", ["text", "coding", "vision"], False),
      ("custom-openai-compatible", "Custom OpenAI-compatible", "UE_CUSTOM_API_KEY", ["text", "coding"], False),
    ]
    return [{"id": ident, "provider": name, "configured": bool(os.environ.get(key)) and (ident != "custom-openai-compatible" or bool(os.environ.get("UE_OPENAI_BASE_URL"))), "credential_source": f"environment:{key}", "capabilities": caps, "adapter": adapter, "base_url_configured": bool(os.environ.get("UE_OPENAI_BASE_URL")) if ident == "custom-openai-compatible" else None} for ident, name, key, caps, adapter in registry]


def list_sessions() -> list[dict[str, Any]]:
    with db() as conn:
        rows = conn.execute("SELECT s.*, (SELECT content FROM messages m WHERE m.session_id=s.id ORDER BY m.created_at DESC LIMIT 1) AS last_message, (SELECT COUNT(*) FROM messages m WHERE m.session_id=s.id) AS message_count FROM sessions s ORDER BY updated_at DESC").fetchall()
    return [dict(row) for row in rows]


def create_session(name: str, folder: str = "My Projects") -> dict[str, Any]:
    name = name.strip()[:80]
    folder = folder.strip()[:80] or "My Projects"
    if not name: raise ValueError("Session name is required.")
    ident, stamp = str(uuid.uuid4()), now()
    with db() as conn: conn.execute("INSERT INTO sessions VALUES(?,?,?,?,?)", (ident, name, folder, stamp, stamp))
    event("session.created", {"id": ident, "name": name, "folder": folder})
    return {"id": ident, "name": name, "folder": folder, "created_at": stamp, "updated_at": stamp}


def get_session(ident: str) -> dict[str, Any]:
    with db() as conn:
        row = conn.execute("SELECT * FROM sessions WHERE id=?", (ident,)).fetchone()
        if row is None: raise ValueError("Session not found.")
        result = dict(row)
        result["messages"] = [dict(m) for m in conn.execute("SELECT * FROM messages WHERE session_id=? ORDER BY created_at", (ident,))]
    return result


def _openai_chat(session_id: str, model: str, prompt: str) -> str:
    key = os.environ.get("OPENAI_API_KEY")
    if not key: raise ValueError("OpenAI is not connected. Set OPENAI_API_KEY in the server environment, then restart the app.")
    history = get_session(session_id)["messages"][-20:]
    if history and history[-1]["role"] == "user" and history[-1]["content"] == prompt: history = history[:-1]
    messages = [{"role": m["role"], "content": m["content"]} for m in history if m["role"] in {"user", "assistant"}]
    messages.append({"role": "user", "content": prompt})
    payload = json.dumps({"model": model, "messages": messages}).encode()
    req = urllib.request.Request("https://api.openai.com/v1/chat/completions", data=payload, headers={"Authorization": f"Bearer {key}", "Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req, timeout=90) as response: body = json.load(response)
    except urllib.error.HTTPError as exc:
        details = exc.read(2000).decode(errors="replace")
        raise ValueError(f"OpenAI request failed ({exc.code}). Check connection, model access, and API credits.") from None
    except (urllib.error.URLError, TimeoutError): raise ValueError("Could not reach OpenAI. Check the server network connection and retry.") from None
    return body["choices"][0]["message"]["content"]


def test_openai_connection() -> dict[str, Any]:
    key = os.environ.get("OPENAI_API_KEY")
    if not key: raise ValueError("OPENAI_API_KEY is not configured on the server.")
    req = urllib.request.Request("https://api.openai.com/v1/models", headers={"Authorization": f"Bearer {key}"})
    try:
        with urllib.request.urlopen(req, timeout=25) as response: data = json.load(response)
    except urllib.error.HTTPError as exc:
        raise ValueError(f"OpenAI credential validation failed ({exc.code}). Check the key and account access.") from None
    except (urllib.error.URLError, TimeoutError): raise ValueError("Could not reach OpenAI to validate the credential.") from None
    models = [item.get("id") for item in data.get("data", []) if item.get("id")]
    event("provider.validated", {"provider":"openai", "model_count":len(models)})
    return {"provider":"openai", "validated":True, "models_available":len(models)}


def send_message(session_id: str, content: str, provider: str = "auto", model: str = "gpt-4o-mini") -> dict[str, Any]:
    content = content.strip()
    if not content or len(content) > 100000: raise ValueError("Message must contain 1–100,000 characters.")
    get_session(session_id)
    stamp = now()
    with db() as conn: conn.execute("INSERT INTO messages VALUES(?,?,?,?,?,?,?)", (str(uuid.uuid4()), session_id, "user", content, None if provider == "auto" else provider, model, stamp))
    wants_video = re.search(r"\b(generate|create|make|render|produce|generation|generated)\b.{0,100}\b(video|clip|animation)\b|\b(video|clip|animation)\b.{0,60}\b(generation|generated|create|make)\b", content, re.I)
    wants_image = re.search(r"\b(generate|create|make|draw|render|produce|generation|generated)\b.{0,100}\b(image|picture|artwork|illustration)\b|\b(image|picture|artwork|illustration)\b.{0,60}\b(generation|generated|create|make)\b", content, re.I)
    if wants_video or wants_image:
        medium = "video" if wants_video else "image"
        answer = f"I can plan a {medium} workflow, but no {medium}-generation engine is connected in this workspace yet. The available OpenAI adapter currently returns text only, so I have not claimed or created a {medium}. Connect a compatible generation provider or tool to run this request."
        stamp = now()
        with db() as conn:
            conn.execute("INSERT INTO messages VALUES(?,?,?,?,?,?,?)", (str(uuid.uuid4()), session_id, "assistant", answer, "agent", "capability-resolver", stamp))
            conn.execute("UPDATE sessions SET updated_at=? WHERE id=?", (stamp, session_id))
        event("agent.capability_missing", {"session_id": session_id, "capability": f"{medium}-generation"})
        return {"role":"assistant", "content":answer, "provider":"agent", "model":"capability-resolver", "created_at":stamp}
    available = {p["id"]: p for p in providers()}
    chosen = "openai" if provider == "auto" else provider
    if chosen not in available or not available[chosen]["adapter"]:
        raise ValueError("No request adapter is implemented for that provider. Select OpenAI when configured, or choose Local analysis.")
    if not available[chosen]["configured"]: raise ValueError(f"{available[chosen]['provider']} is not connected. Configure its server environment credential first.")
    try: answer = _openai_chat(session_id, model, content)
    except Exception as exc:
        event("agent.request_failed", {"session_id": session_id, "provider": chosen, "error": str(exc)})
        raise
    stamp = now()
    with db() as conn:
        conn.execute("INSERT INTO messages VALUES(?,?,?,?,?,?,?)", (str(uuid.uuid4()), session_id, "assistant", answer, chosen, model, stamp))
        conn.execute("UPDATE sessions SET updated_at=? WHERE id=?", (stamp, session_id))
    event("agent.response", {"session_id": session_id, "provider": chosen, "model": model})
    return {"role": "assistant", "content": answer, "provider": chosen, "model": model, "created_at": stamp}
