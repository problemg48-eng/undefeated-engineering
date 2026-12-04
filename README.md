# COSMIC AI Toolkit

Local-first AI workspace with persistent sessions, a searchable provider capability directory, and one real OpenAI chat adapter. The existing engineering tools remain available through the API.

**Current status:** an early Android application and the existing web/API prototype share this repository. Android source is Kotlin + Compose + Room. Python provides a separate remote-agent/API service; Rust provides native core primitives. The native app does not yet include every provider or media engine described in the product direction.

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

### Android

Open this repository in Android Studio or set `ANDROID_HOME` to an installed Android SDK (API 36), then run `gradle :androidApp:assembleDebug`. Install `androidApp/build/outputs/apk/debug/androidApp-debug.apk` on an Android 8.0+ device. Current Termux environment has no Android SDK/NDK or attached device, so APK and installation verification must be run on a machine with those tools.

### Rust native core

Run `cargo test --manifest-path rust-core/Cargo.toml`. On Android shared storage, set `CARGO_TARGET_DIR` to a private executable directory such as `$TMPDIR/cosmic-rust-target`. The current crate is not yet wired into Android via JNI/UniFFI.

The Android application persists sessions/messages, offers provider and model directories, stores local credentials using Android Keystore-backed encryption, validates OpenAI API keys against OpenAI's models API, and sends text requests through its OpenAI adapter. The Python service includes a provider registry and agent endpoints; configure `UE_API_TOKEN` for remote access and use HTTPS. The older web application can create projects, inspect uploads (up to 20 MiB), validate Python source, and run explicitly approved workspace scripts. API routes are documented in [API_REFERENCE.md](docs/API_REFERENCE.md).

## Security boundaries

- API keys are read from environment variables and never stored in SQLite. `OPENAI_API_KEY` enables the implemented OpenAI chat adapter.
- User uploads are analyzed in memory and not retained. Archive members are listed, not extracted.
- The execution endpoint runs a Python file from a registered project only after `approved: true`, uses an argument array (no shell), a clean environment, isolated Python mode and a 10-second timeout. This is a workspace and timeout boundary, **not an OS sandbox**; only run trusted code. Keep the API bound to localhost.
- SQLite event records track project creation, analysis and execution. They are local audit records, not tamper-proof logs.
- APK/DEX/ELF and other binary reports identify container and file metadata; they do not claim source recovery, disassembly or runtime analysis.

## Implemented and planned

Working: Kotlin/Compose navigation and onboarding, persistent Android sessions/messages, provider/model directories with capability metadata, Android Keystore credential storage, direct OpenAI validation/chat, remote agent bearer-token client/server boundary, Python agent/capability/provider modules, approval-state Rust task primitives, and the existing web/API project and analysis workflows.

Not implemented: official OAuth callbacks, native Android Rust binding, integrated local inference, direct Android adapters besides OpenAI, production remote orchestration beyond the current text-agent endpoint, real image/video generation or editing, audio, research/search, attachment upload, generated asset handling, persistent background work, and execution sandboxing. Provider/model directory entries are not proof that an integration is connected. Unsupported features are not represented as working integrations.

## GitHub

The repository is intended to publish as `problemg48-eng/undefeated-engineering` after local verification. See [ROADMAP.md](docs/ROADMAP.md) for staged expansion.
