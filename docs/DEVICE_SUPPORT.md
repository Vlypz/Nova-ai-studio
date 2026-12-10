# Device support and setup

## Android phone

The Android app can:
- open apps through Android intents when the target app exposes a launch activity;
- open URLs and mail handlers;
- manage its own settings and connector metadata;
- connect to a paired Windows agent on a trusted local network;
- send chat requests to a configured local or hosted OpenAI-compatible endpoint.

Android does not permit a normal app to silently install arbitrary system software, inspect every installed package, control every other app, or bypass user consent. Screen interaction beyond standard intents requires explicitly enabled Android services and platform permissions.

### Android SDK

A complete Android Studio + SDK toolchain is not automatically installable on every standard Android phone. NOVA detects Android device capability and can route builds to a paired computer/build host. Phone-side command-line builds may be added only for environments that meet the required storage, architecture, Java, and toolchain constraints.

## Windows PC / laptop

The Windows agent is the desktop bridge for:
- detecting supported applications;
- opening approved applications;
- opening a browser URL;
- listing files inside the NOVA workspace;
- detecting Unity Hub Editor installations;
- opening a Unity project located inside the workspace.

Unity Editor, Blender, Unreal Editor, Visual Studio, and similar desktop applications must be installed on the PC. NOVA's connector manager can detect or connect to them; it cannot make desktop software run natively on a phone.

## Trusted LAN pairing

1. Run `python run_agent.py --lan` on the PC.
2. Allow the agent through the private-network firewall only.
3. Copy the private LAN IP and generated pairing token.
4. Enter both in NOVA Settings and test the connection.
5. Stop the agent when it is not in use.

Never expose the agent directly to the public internet. Use a private VPN for remote access.


## Unity CLI MCP

The Windows agent can launch the Unity CLI MCP server using the installed `unity` executable. Install the Unity CLI, configure Unity Pipeline with `unity pipeline install`, and ensure the Unity project/editor is available. The Android app can then request MCP connection and tool discovery through the paired Windows agent. Tool invocation is an explicit command and should only use a tool after checking its description and inputs.

Unity's current migration guide identifies `unity mcp` as the replacement for the deprecated MCP server bundled with the in-Editor AI Assistant package: https://docs.unity.com/en-us/unity-cli/replace-mcp-server-unity-cli
