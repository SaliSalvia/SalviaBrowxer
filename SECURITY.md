# Security Policy

## Supported Versions

Security fixes are prioritized for the latest released version of **SalviaBrowxer** (`v2.5.1+`).

## Reporting a Vulnerability

Please **do not** open a public GitHub issue for security vulnerabilities.

Instead, report vulnerabilities privately to the repository maintainers via **GitHub Security Advisories** (`Security -> Report a vulnerability`) or by contacting the maintainer listed on the repository profile.

### What to Include
- Affected version / commit hash
- Steps to reproduce or minimal proof of concept
- Potential impact (e.g., incognito isolation, Keystore vault, WebView bridge, download path safety, SSL handling)

### Response Commitment
- **Acknowledgement:** within 72 hours
- **Triage & fix target:** within 90 days (critical issues prioritized faster)
- **Disclosure:** coordinated after a patched release is available

## Local Encryption Architecture
- **Password Vault:** Hardware-backed Android Keystore `AES/GCM/NoPadding` (256-bit) with a unique random 12-byte IV per encrypted field.
- **Full Backup / Restore:** `PBKDF2WithHmacSHA256` (120,000 iterations, random 16-byte salt) deriving a 256-bit `AES/GCM/NoPadding` key with a random 12-byte IV.
- **Incognito Isolation:** Private tabs use isolated WebView profiles where supported, block media detection by default, apply `FLAG_SECURE`, and exclude history/reading list writes.
- **Zero Mandatory Telemetry:** No analytics SDKs, crash-upload endpoints, or forced cloud accounts exist in SalviaBrowxer.
