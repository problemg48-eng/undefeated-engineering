# Undefeated Engineering (UE)

Local-first engineering workspace for inspecting software artifacts, generating small projects, validating Python source and running explicitly approved project scripts.

**Current status:** working foundation, not the full platform described in the master directive. The current implementation uses Python's standard library and browser JavaScript so it runs without third-party packages.

## Requirements

- Python 3.11 or later (verified with Python 3.14 in the development environment)
- A modern browser

## Run locally

```sh
python -m apps.api.ue.server
```

Open <http://127.0.0.1:8000>. The default project workspace and SQLite database live under `~/.ue-workspace`. Override them with `UE_WORKSPACE` and `UE_DB`; set `UE_HOST` and `UE_PORT` to change the listener. The server binds to loopback by default.

## Development and verification

```sh
python -m unittest discover -s tests -v
python -m compileall -q apps/api/ue tests
```

The dashboard can create Python CLI and static web projects, inspect uploaded files (up to 20 MiB), parse Python source, display provider configuration state and list projects. API routes are documented in [API_REFERENCE.md](docs/API_REFERENCE.md).

## Security boundaries

- API keys are read from environment variables and never stored in SQLite. See `.env.example` for supported names.
- User uploads are analyzed in memory and not retained. Archive members are listed, not extracted.
- The execution endpoint runs a Python file from a registered project only after `approved: true`, uses an argument array (no shell), a clean environment, isolated Python mode and a 10-second timeout. This is a workspace and timeout boundary, **not an OS sandbox**; only run trusted code. Keep the API bound to localhost.
- SQLite event records track project creation, analysis and execution. They are local audit records, not tamper-proof logs.
- APK/DEX/ELF and other binary reports identify container and file metadata; they do not claim source recovery, disassembly or runtime analysis.

## Implemented and planned

Working: local API/UI, SQLite project/event persistence, two real project templates, archive/source metadata inspection, Python AST validation, approval-gated Python execution, environment-based provider status, and an explicit no-evidence/no-forecast response.

Planned: real provider request/streaming adapters; richer APK/DEX and native binary analysis; multi-language parsers and build tools; project editing/version history; agent orchestration; research ingestion with citations; stronger process isolation; migrations, deployment and scalable storage. Unsupported divisions are not represented as completed.

## GitHub

The repository is intended to publish as `problemg48-eng/undefeated-engineering` after local verification. See [ROADMAP.md](docs/ROADMAP.md) for staged expansion.
