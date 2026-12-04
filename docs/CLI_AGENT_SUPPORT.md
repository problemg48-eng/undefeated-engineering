# CLI agent support and platform limits

The CLI inventory is informational and capability-gated. It does not install CLIs, infer a successful login from a credential variable, or turn an API provider into a CLI adapter. On Android/Termux, process execution is disabled because the listed vendors do not document Android as a supported host. An installed binary is reported as inventory-only.

## Verified vendor distribution information

| Agent | Official distribution information | Integration status |
| --- | --- | --- |
| DeepSeek | [Download page](https://www.deepseek.com/en/download/) lists DeepSeek Harness for macOS and Windows. The separately available DeepSeek API is not a CLI. | No official standalone CLI located; unavailable as a CLI adapter. |
| Google Antigravity | [CLI getting started](https://antigravity.google/docs/getting-started?tab=cli) and [CLI reference](https://antigravity.google/docs/cli/reference) document the `agy` CLI, headless prompt mode, JSON streaming, and sandbox flag. | Inventory only; the documented sandbox flag is not treated as a read-only policy. |
| Moonshot Kimi Code | [Getting started](https://moonshotai.github.io/kimi-code/en/guides/getting-started.html) documents its installer/npm distribution, Node.js prerequisite, and `kimi` CLI. | Inventory only; no verified read-only sandbox profile implemented. |
| Anthropic Claude Code | [Setup](https://code.claude.com/docs/en/setup) documents official native installer, Homebrew, WinGet, and Linux package installation. | Inventory only; no verified read-only sandbox profile implemented. |
| OpenAI Codex CLI | [Codex CLI docs](https://learn.chatgpt.com/docs/codex/cli) document the CLI and non-interactive execution. [Security docs](https://learn.chatgpt.com/docs/agent-approvals-security) describe read-only sandbox and approval modes. | Read-only profile is enabled on a supported desktop Linux host. |
| xAI Grok Build CLI | [Headless scripting](https://docs.grok.com/build/cli/headless-scripting) documents `grok` scripted mode and streaming JSON; [sandbox docs](https://docs.grok.com/build/features/sandbox) document strict sandbox mode and host requirements. | Inventory only; strict sandbox is not treated as a read-only policy. |
| Google Gemini CLI | [Installation](https://github.com/google-gemini/gemini-cli/blob/main/docs/get-started/installation.mdx), [headless mode](https://github.com/google-gemini/gemini-cli/blob/main/docs/cli/headless.md), and [sandboxing](https://github.com/google-gemini/gemini-cli/blob/main/docs/cli/sandbox.md) document npm installation, stream-json, and container-backed sandboxing. | Inventory only; container sandboxing is not treated as a read-only policy. |

Vendor support and command interfaces can change. Recheck the linked official documentation before expanding a profile. The current host target is intentionally conservative: non-Android Linux, x86_64/ARM64, glibc 2.28+, with each vendor's native sandbox. The profiles are not asserted to work on Android, Termux, Bionic, or musl.

## Adapter guarantees and limits

- Discovery checks the executable and attempts its documented version command. Authentication remains `unknown`; an environment variable is only reported as present, and saved interactive OAuth sessions are not inspected or verified.
- Commands are launched with `create_subprocess_exec`, never through a shell. The selected prompt is passed as one argument. No agent is installed automatically.
- Task submission requires explicit approval, an existing workspace under `UE_WORKSPACE`, and a supported host. At most three registered agents may be selected, but currently only the Codex CLI has an executable profile. Cancellation terminates the process group; output and exit status are streamed as NDJSON.
- Codex runs with its documented read-only sandbox and on-request approval mode. The application does not relay individual command approvals or allow writes. Other sandbox flags only establish isolation, not read-only behavior, so Antigravity, Grok, and Gemini remain inventory-only until a verified read-only policy exists.
- Parallel agents receive the same prompt but do not share live messages or automatically combine results beyond the execution timeline. Cross-agent planning, context exchange, and failure-driven replanning are not implemented.
- These are desktop-host integrations exposed by the Python API, not Android-native CLI integrations. Android-to-desktop transport, paired-host identity, and remote task authorization UX remain separate work.
