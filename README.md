# NOVA AI STUDIO

**Autonomous AI engineering workspace** — Android control app + Windows companion agent + extensible connector system.

> This repository is the first working foundation, not a claim that every planned capability is already complete. The current milestone provides an Android interface, a secure-by-default Windows agent, local model-provider configuration, device/app launch commands, Unity discovery/opening, and a connector catalog. Broader computer-use, full MCP tool orchestration, app cloning, native porting, and advanced multi-agent workflows are staged for subsequent milestones.

## Project principles

- Real implementations only. No empty files or fake progress indicators.
- Local-first: connect to a local OpenAI-compatible model endpoint (for example, an Ollama-compatible server) by default. A remote provider can be configured explicitly.
- Android is the mobile control surface. Desktop-only tools such as Unity Editor and Blender run on a computer and are reached through the Windows companion agent.
- Connector availability is detected per device. A catalog entry is not shown as installed until its capability is actually detected.
- Destructive actions, arbitrary shell execution, credential exposure, and unsafe downloads are not enabled by default.

## Repository layout

```
app/                         Android application (Kotlin + Jetpack Compose)
windows-agent/               Local Windows companion agent (Python standard library)
docs/                        Architecture, setup, security and roadmap
.github/workflows/           Android and agent CI
```

## Quick start

### Android app

1. Open this repository in Android Studio.
2. Install the Android SDK platform/build tools requested by Gradle.
3. Sync Gradle and run the `app` configuration on an Android 8.0+ device (API 26+).
4. In **Settings**, configure either:
   - a local OpenAI-compatible endpoint reachable from the phone (preferred), or
   - a provider endpoint and API key that you control.
5. For PC control, start the Windows agent on the same trusted Wi-Fi network and enter its address and pairing token in **Settings**.

The app does not silently install Android Studio or a complete Android SDK on a regular phone. Android SDK builds on a phone require a separately supported toolchain; the reliable route is the Windows agent or another configured build machine.

### Windows companion agent

Requirements: Windows 10/11 and Python 3.10+.

```powershell
cd windows-agent
python run_agent.py
```

By default the agent listens only on `127.0.0.1`. To allow the Android app on the same trusted LAN to connect:

```powershell
python run_agent.py --lan
```

The agent prints a random pairing token on first run. Find the PC's private LAN IP with `ipconfig`, then enter `http://PC-LAN-IP:8765` and the token in the Android app. Do not expose port 8765 to the public internet or configure router port-forwarding. For remote access, use a private VPN and firewall rules.

The agent only supports explicit, allow-listed operations. It does **not** provide an unrestricted remote terminal or arbitrary command execution.

## Current command examples

In the Android Agent chat:

- `buka chrome` — open Chrome on the phone.
- `buka gmail` — open Gmail (or the available mail handler).
- `buka https://example.com` — open a website on the phone.
- `pc buka chrome` — ask the paired Windows agent to open Chrome.
- `pc buka blender` — ask the paired Windows agent to open Blender if detected.
- `pc unity status` — inspect detected Unity Editor installations.
- `pc unity mcp connect` — start the Unity CLI MCP server and discover tools.
- `pc unity mcp tools` — list available Unity MCP tools.
- `pc unity mcp call TOOL_NAME {"key":"value"}` — explicitly invoke a listed tool.
- `pc buka unity <project-path>` — open a Unity project only when it is inside the configured NOVA workspace.

General chat uses the configured OpenAI-compatible model endpoint. Without a model endpoint, NOVA still offers the built-in device commands and connection diagnostics; it does not pretend an LLM is available.

## Unity and MCP

Unity Editor is a desktop application. On Android, NOVA can control a paired computer; it cannot run the Windows Unity Editor natively.

The Windows agent discovers Unity Hub Editor installations and can open a project in the NOVA workspace. Unity MCP is catalogued as a desktop connector. A compatible Unity MCP server must be installed/configured in the Unity environment before AI tool calls can be routed to it. The transport adapter is being developed separately; listing a connector does not imply that a server is already connected.

## Build automation

GitHub Actions builds the Android debug APK on pushes and pull requests and stores it as a workflow artifact. Tagging a version such as `v0.1.0` creates a GitHub Release containing debug and release APKs after successful builds.

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Setup and device limits](docs/DEVICE_SUPPORT.md)
- [Security model](docs/SECURITY.md)
- [Development roadmap](docs/ROADMAP.md)

## Status

Current milestone: **M0 — runnable foundation**. CI results and release artifacts are the source of truth for build status.
