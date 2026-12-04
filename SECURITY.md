# Security policy

Report suspected vulnerabilities privately to the repository owner via GitHub's security advisory feature. Do not include secrets or private user artifacts in reports.

The development server binds to loopback. Do not expose it to an untrusted network: the initial API has no authentication. Only approve execution of code you trust. The execution endpoint is not a hardened sandbox. Upload inspection keeps file bytes in memory and does not extract archive contents.
