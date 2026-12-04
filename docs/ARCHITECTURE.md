# Architecture

The current increment is a single-process, local-first browser application. `apps/api/ue/core.py` owns SQLite persistence, session/chat services, provider metadata, and reusable engineering operations. `server.py` exposes the HTTP API and serves `apps/web`. The browser UI calls same-origin JSON routes. SQLite is initialized with idempotent `CREATE TABLE IF NOT EXISTS` statements; formal migrations are deferred.

## Current data and contracts

- `sessions`: persistent UUID, name, folder and created/updated timestamps.
- `messages`: persistent UUID, session UUID, role, text content, provider/model identifiers and timestamp. Media attachments are not yet represented.
- `events`: local structured audit events for created sessions, completed responses and failed requests.
- Provider adapter registry: provider ID/display name, declared capability metadata, environment credential presence, and an explicit adapter implementation flag. Capability metadata is descriptive; it does not imply a discovered model-level capability.
- Current chat adapter contract: session ID + text + `openai` provider ID + model ID → persisted user/assistant messages. The server reads `OPENAI_API_KEY`; it never returns the key. Requests go to the official OpenAI Chat Completions endpoint. `POST /api/providers/openai/test` validates the configured credential against the provider models endpoint. No arbitrary tool calls or generated code are executed.

## Request lifecycle and boundaries

Browser composer → session API → implemented-adapter check → provider credential presence check → OpenAI chat request with recent text history → persisted response → chat UI. Errors are surfaced as useful messages; provider success is only shown after a real response. Prompts and recent conversation text are sent to OpenAI when the user submits a request. Other providers currently have directory metadata only. Credentials must be configured in the local server environment; the browser does not collect or persist secrets. The server remains unauthenticated and should bind to loopback.

The current runtime does not implement Android permissions or scoped storage. The workspace root is the host-side application data directory, and existing project execution remains approval-gated with the limitations described in the README.

Uploads are bounded and analyzed in memory. ZIP directory entries are inspected without extracting files. Project paths are resolved beneath a configured workspace. Python execution requires an explicit approval boolean and is logged; process timeout and clean environment do not constitute a security sandbox.

Provider credentials are detected through environment variables only. No model request is currently made. Modules planned in the master specification are not inferred to exist merely from names or dashboard divisions.
