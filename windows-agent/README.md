# NOVA Windows Agent

Python 3.10+ companion service. Standard-library only; no third-party package install is required.

## Start

```powershell
python run_agent.py
```

Loopback-only mode is safest and is the default. For Android access on a trusted private Wi-Fi network:

```powershell
python run_agent.py --lan
```

The first run creates a random bearer token at `~/.nova-agent/config.json` and prints it. Enter the token and PC LAN URL in the Android app. The token is never committed to Git.

## Workspace

By default, files are confined to `~/NOVA-Workspace`. Set `NOVA_WORKSPACE` to another directory before starting the process if needed.

## Supported API

- `GET /health` — health check.
- `GET /v1/capabilities` — host capabilities.
- `GET /v1/connectors` — connector detection catalogue.
- `GET /v1/apps` — allow-listed app discovery.
- `GET /v1/unity/editors` — installed Unity Editor discovery.
- `GET /v1/files` — list workspace entries.
- `POST /v1/apps/launch` — launch an allow-listed app.
- `POST /v1/browser/open` — open an HTTP(S) URL.
- `POST /v1/unity/open` — open a Unity project inside the workspace.

All routes except `/health` require `Authorization: Bearer <token>`.

This initial agent intentionally does not expose arbitrary command execution, arbitrary URL fetching, remote file deletion, or unrestricted desktop input automation.
