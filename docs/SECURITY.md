# Security model

NOVA can operate devices, so the default posture is conservative.

- Windows agent binds to `127.0.0.1` unless `--lan` is explicitly supplied.
- Every non-health API endpoint requires a random bearer token.
- The token is generated locally and stored in the user's home directory.
- The agent has no unrestricted terminal endpoint.
- App launching uses a fixed application allow-list.
- Browser URLs must use HTTP or HTTPS.
- Filesystem listing is confined to the NOVA workspace.
- Unity project paths must be inside that workspace.
- MCP endpoints are restricted to loopback or private-network addresses.
- The Android app stores provider credentials in an encrypted Android Keystore-backed value.
- The user should use a trusted LAN or private VPN and should never port-forward the agent to the public internet.

Before adding computer-use, terminal, app-installation, or file-write features, require explicit permissions, show the planned action, log the action, and provide a stop control. Destructive or externally visible actions should require confirmation.
