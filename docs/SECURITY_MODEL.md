# Security model

Trust boundary: single local user on a trusted device. The HTTP service binds to loopback by default but has no authentication, CSRF defense or multi-user authorization. Do not bind it publicly.

Input: request body is size-limited; upload decoding and hashing happen in process; ZIP files are not expanded. Project names are normalized, file execution rejects absolute/traversal paths and resolved paths must remain below the workspace. Execution requires `approved: true`, uses `subprocess.run` without a shell, isolated Python mode, a 10 second timeout and restricted environment. Python code can still access the host user account and filesystem; this is not OS-level isolation. Run only code you trust.

Secrets: providers expose configured/not-configured state based on environment names; the API never returns credential values or persists them. SQLite may contain local project paths, metadata and execution output. Protect the workspace as user data.
