# Native Core & AI Infrastructure Contracts

## Rust Core Engine (`rust-core/`)

### Public API Surface

The current crate is a native Rust library with serializable APIs. It is not yet linked from Android via JNI/UniFFI.

| API | Responsibility |
|-----|----------------|
| `CosmicError` | Typed input, path, and I/O errors |
| `FileProcessor` | File name/type/size/hash metadata; no extraction or execution |
| `TaskManager` | Approval state records; no command execution |
| `WorkspaceManager` | Canonical workspace root and path traversal checks |
| `CapabilityProfile` | Separates model features from connected external tools |

### Kotlin Integration Status

The current crate denies unsafe Rust and contains no JNI exports or generated UniFFI bindings. Android app code does not call into this crate yet. A later integration needs an explicit FFI contract, Android NDK targets, build configuration, and device verification.

### Build Prerequisites

- Rust 1.75+ (edition 2021)
- Target: `aarch64-linux-android` (primary), `x86_64-unknown-linux-gnu` (dev/test)
- Dependency versions are constrained in `Cargo.toml`/`Cargo.lock`; crates may need downloading on first build.

**Current environment:** JDK 17, Gradle, and Rust are available in the Termux environment. The Android SDK and NDK are not installed, so Android APK compilation and device installation are not currently possible. Rust tests should use a target directory under `$TMPDIR` because shared Android storage does not permit executing build scripts.

---

## Python Agent Infrastructure (`apps/api/ue/`)

### Module Responsibilities

| File | Role | External Deps |
|------|------|--------------|
| `core.py` | SQLite persistence, sessions, projects, OpenAI adapter, file analysis, execution | stdlib only |
| `capabilities.py` | Universal Model Capability Registry | stdlib only |
| `provider_adapters.py` | Multi-provider HTTP adapters (OpenAI, Anthropic, Gemini, DeepSeek, OpenRouter) | `httpx` |
| `agent_engine.py` | Intent detection, task planning, model selection, workflow orchestration | `httpx`, stdlib |
| `server.py` | HTTP routing, static serving, agent initialization | stdlib + internal imports |

### Provider Adapter Contract

Every adapter implements `ProviderAdapter` ABC:

```python
class ProviderAdapter(abc.ABC):
    @abstractmethod
    def provider_id(self) -> str: ...

    @abstractmethod
    async def chat_completion(self, model: str, messages: list[dict]) -> dict: ...

    @abstractmethod
    async def validate_connection(self) -> bool: ...

    @abstractmethod
    async def model_discovery(self) -> list[str]: ...

    @property
    @abstractmethod
    def default_model(self) -> str: ...

    @property
    @abstractmethod
    def api_key_env_var(self) -> str: ...
```

**Rate limiting:** Each adapter tracks `RateLimitInfo` (remaining requests, reset timestamp). On 429, raises `ProviderError(type=RATE_LIMIT)` with retry-after metadata. Callers must handle gracefully.

**Credential isolation:** Keys read exclusively from `os.environ`. Never logged, never serialized into responses, never stored in SQLite. Validation endpoints return boolean/count only.

### Capability Registry Separation Principle

Model capabilities ≠ tool availability ≠ execution engine support.

- A model marked `CODING` can generate code text but does NOT inherently execute it.
- An image-generation *tool* (e.g., Stable Diffusion XL profile) enables workflows without claiming any LLM natively generates images.
- The registry distinguishes:
  - `ModelCapability`: What the model outputs/consumes natively.
  - `ToolCapability`: What external tools/services provide.
  - Orchestration logic maps intents → required capabilities → available providers/tools → fallback messaging.

This prevents false claims like "GPT-4o can generate videos" when only a connected video tool makes that possible.

### Security Boundaries Enforced

| Boundary | Implementation | Limitation |
|----------|---------------|------------|
| Credential exposure | Android API keys and remote-agent token use an Android Keystore-backed AES-GCM key; Python provider keys come from environment variables | Requires correct deployment hygiene |
| Execution approval | Boolean gate + workspace path validation + subprocess arg-array | Not OS-sandboxed; trusts approved scripts |
| Upload bounds | 20 MiB hard cap; in-memory processing; ZIP listing without extraction | Large archives may cause memory pressure |
| Path traversal | `inside_root()` resolves symlinks; rejects escapes | Depends on canonical filesystem semantics |
| Network policy | Loopback binding default; remote agent routes require `UE_API_TOKEN`; non-loopback bind is rejected without it | Expose remote access through HTTPS (for example, a TLS reverse proxy); the Python server itself serves HTTP |
| Audit trail | SQLite event table; mutable local records | Not tamper-proof; forensic-grade logging deferred |

### Testing Strategy

Unit tests mock external HTTP calls (`unittest.mock.patch`). Integration tests use temp dirs/workspaces. No test presents mocks as production integrations. Coverage targets:

- ✅ Capability registry CRUD + filtering
- ✅ Provider adapter instantiation + credential presence checks
- ✅ Intent detector pattern matching accuracy
- ✅ Task state transitions + persistence round-trip
- ❌ Live provider API calls (require real keys/network)
- ✅ Rust core unit tests (capability routing, approval state, metadata, and path traversal)
- ❌ Rust-JNI bridge behavior (no binding exists yet)

Run locally after installing deps:

```bash
pip install httpx pytest
python -m pytest tests/ -v
```

Or standard unittest:

```bash
PYTHONPATH=. python -m unittest discover -s tests -v
```

---

## Integration Documentation for Primary Developer (GPT/Codex)

### Handoff Points

1. **Rust Core → Kotlin UI**: Define and implement JNI/UniFFI bindings before the Android app can call native code. Keep the current crate's APIs as the initial surface: `FileProcessor::analyze`, `TaskManager`, and `WorkspaceManager`.

2. **Android → Python Agent**: Configure the remote endpoint in Android Settings → Workspace. The Android client stores its bearer token using Android Keystore-backed encryption and calls `/api/agent/ping` and `/api/agent/message`. Set the same token as `UE_API_TOKEN` on the server. Use HTTPS for non-loopback Android connections.

3. **Python Agent → Web Frontend**: The server wires `/api/agent/*` routes. The web prototype remains a separate integration surface.

4. **Shared Data Models**: Align Python dictionaries with serde structs (Rust). Use snake_case consistently across boundaries. Validate schema drift during CI.

5. **Branch Isolation**: Changes are on the `cosmic-android-primary` branch pending review. Do not auto-merge conflicting work. Coordinate if contributors touch overlapping files.

6. **Missing Credentials / Dependencies**: Document which environment variables enable which features. Flag unimplemented adapters explicitly in UI so users don’t expect silent failures.

### Verification Checklist Before Merge

- [x] Python test suite and compileall pass in the current environment
- [x] Rust native core unit tests pass
- [ ] Android Kotlin compilation and APK build (Android SDK unavailable in this environment)
- [ ] No accidental overwrite of existing working code (diff reviewed manually)
- [ ] New files placed under expected directories (`rust-core/`, `tests/`, etc.)
- [ ] Docs updated alongside implementation (`NATIVE_CORE_CONTRACTS.md`, README additions)
- [ ] Security notes preserved (loopback-only warning, non-sandbox disclaimer retained)

---

## Known Gaps Requiring Follow-Up Work

| Area | Status | Priority | Owner Suggestion |
|------|--------|----------|------------------|
| OAuth flows | Not implemented | High | Needs official provider app registration and redirect configuration |
| Streaming responses | Absent everywhere | Medium | Critical UX improvement for long generations |
| Encrypted credential vault | Android provider keys and remote token use Keystore; Python provider keys remain environment variables | High | Required before multi-user/public deploy |
| Background job queue | Not integrated with Android; server task APIs are separate | Medium | Needed for async media generation pipelines |
| FFmpeg pipeline integration | Stubbed in tool profiles | Low-Medium | Real binary invocation + progress reporting |
| Mobile offline sync | Out of scope v0.x | Future | Consider CRDT-based conflict resolution later |
| Formal DB migrations | Uses idempotent CREATE IF NOT EXISTS | Medium | Add Alembic-equivalent migration framework soon |
| Performance benchmarks | None yet | Low | Profile hot paths post-functional-completeness |

These gaps are acknowledged honestly—not simulated as complete—and tracked separately from current deliverables.
