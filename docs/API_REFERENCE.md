# API reference

JSON endpoints are served by the local server at `http://127.0.0.1:8000`.

| Method and route | Behavior |
| --- | --- |
| `GET /api/health` | Liveness and configured workspace path |
| `GET /api/projects` | Projects recorded in SQLite |
| `POST /api/projects` | `{ "name": "demo", "kind": "python-cli" }`; also accepts `web`; writes actual files |
| `GET /api/events` | Latest 100 structured local audit events |
| `GET /api/providers` | Environment-based credential presence, never values |
| `POST /api/providers/openai/test` | Checks the configured key against OpenAI's models endpoint; returns validated status and model count |
| `GET /api/sessions` | Persistent sessions with folder, message count and last message preview |
| `POST /api/sessions` | `{ "name": "Creative project", "folder": "My Projects" }`; creates a persistent session |
| `GET /api/sessions/{id}` | Session metadata and ordered persisted messages |
| `POST /api/sessions/{id}/messages` | `{ "content": "...", "provider": "auto" or "openai", "model": "gpt-4o-mini" }`; calls OpenAI only when `OPENAI_API_KEY` is configured |
| `POST /api/rea/analyze` | `{ "name": "file.apk", "content_base64": "..." }`; at most 20 MiB decoded |
| `POST /api/code/validate` | `{ "source": "..." }`; Python AST validation |
| `POST /api/execution/run` | `{ "project_id": "...", "file": "main.py", "approved": true }`; project-local Python execution, 10 second timeout |
| `POST /api/oracle/forecast` | Returns an explicit no-prediction response until sources/research connector exist |

Errors use JSON `{ "error": "..." }`. The API has no authentication and must remain local.

Only the OpenAI chat adapter is implemented. The provider directory's other entries are metadata and are not request-capable. Requests send the current prompt and up to 20 recent text messages to OpenAI. Image/video generation, model discovery, OAuth, streaming, and in-app credential entry are not implemented.
