# NOVA Architecture

## Product shape

NOVA is a multi-device agent platform with three distinct layers:

1. **Android app** — user interface, local Android intents, chat, preferences, and remote control surface.
2. **Windows companion agent** — local process that can discover desktop tools and perform explicitly allow-listed operations.
3. **AI/model layer** — OpenAI-compatible chat endpoint. Local endpoints are preferred; remote endpoints are optional and user-configured.

The app and agent communicate over HTTP on a trusted private network using a random bearer token. The Windows agent binds to loopback by default; LAN access requires an explicit `--lan` startup flag.

## Request flow

```text
User
  |
  v
NOVA Android UI
  |-- Android Device Actions (Intents, browser/mail handlers)
  |-- Model Gateway (configured OpenAI-compatible endpoint)
  |
  +---- trusted LAN + bearer token ----> NOVA Windows Agent
                                           |-- app discovery / app launch
                                           |-- browser open
                                           |-- workspace file listing
                                           |-- Unity Editor discovery / project open
                                           |-- connector capability report
                                           +-- MCP adapter (separate milestone)
```

## Runtime boundaries

- The Android app cannot run the Windows Unity Editor or Blender.
- Desktop software runs on the host computer and is reached through the companion agent.
- Android's package visibility, storage sandbox, background execution, and accessibility restrictions remain in force.
- The agent does not expose arbitrary shell commands or unrestricted filesystem access.
- Unity project paths must resolve beneath the configured NOVA workspace.

## AI provider contract

The Android app sends standard `/v1/chat/completions` requests to a user-configured OpenAI-compatible endpoint. This supports self-hosted model gateways and compatible hosted providers. NOVA does not ship an API key or imply that a model is available when none is configured.

## Connector contract

Each connector needs:
- stable ID and display name;
- supported platform(s);
- installation/connection mode;
- actual capability detection;
- permission requirements;
- health check and useful error state;
- versioned integration metadata.

The catalog distinguishes **available**, **needs setup**, **remote**, and **unsupported**. A catalog entry is not proof of an installed connector.

## Planned expansion

The next milestones add typed agent tools, MCP Streamable HTTP/stdio support, project-aware coding workflows, visual desktop automation with consent, Blender and Unity-specific adapters, app analysis/rebuild workflows, conversion pipelines, and native porting. Each capability will have integration tests and a truthful status.
