# Security Policy

## Supported Versions

Security fixes are applied to the latest Windows 10 desktop snapshot line on `feat/win10-kmp-desktop`.

| Version | Supported |
| --- | --- |
| `0.11.8-win10` (`feat/win10-kmp-desktop`) | Yes |
| `< 0.11.8` | No |

## Scope & Local Security Model

- **Credential Storage**: User session tokens and cookies are stored locally under the configured `data/` directory and protected on Windows via Win32 DPAPI (`CryptProtectData`). Never attach files from `data/config/` or `data/db/` when filing public issues.
- **Extension Sandbox**: `.bilipai.js` and `.bpx` plugins run inside an isolated QuickJS sandbox without host cookies by default and declare explicit network domain permissions. Review third-party extensions before importing them.

## Reporting a Vulnerability

Please **do not** open a public GitHub issue for undisclosed security vulnerabilities (such as sandbox escapes, credential leakage, or arbitrary code execution).

Instead, report vulnerabilities privately through **[GitHub Private Vulnerability Reporting](https://github.com/myqf789/BiliPai-Windows/security/advisories/new)** (or via the maintainer's GitHub profile if advisories are unavailable), including:

1. Affected version / commit hash and Windows build number.
2. Minimal reproduction steps or proof-of-concept payload.
3. Expected impact and any suggested mitigation.

We aim to acknowledge reports within 7 days and publish fixes once verified.
