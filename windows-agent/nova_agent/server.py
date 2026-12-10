"""Authenticated, allow-listed local agent HTTP server."""

from __future__ import annotations

import argparse
import json
import os
import platform
import subprocess
import sys
import threading
import webbrowser
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlparse

from . import __version__
from .connectors import APP_COMMANDS, detect_connectors, find_unity_editors
from .security import is_safe_web_url, load_or_create_token, token_matches
from .mcp_stdio import MCPStdioClient, find_unity_cli


MCP_SESSION: MCPStdioClient | None = None
MCP_TOOLS: list[dict[str, object]] = []
MCP_LOCK = threading.Lock()

WORKSPACE = Path(os.environ.get("NOVA_WORKSPACE", str(Path.home() / "NOVA-Workspace"))).expanduser().resolve()
APP_MUTEX = threading.Lock()


def ensure_workspace() -> None:
    WORKSPACE.mkdir(parents=True, exist_ok=True)


def resolve_workspace_path(value: str | None = None) -> Path:
    ensure_workspace()
    candidate = (WORKSPACE / (value or ".")).resolve()
    if candidate != WORKSPACE and WORKSPACE not in candidate.parents:
        raise ValueError("Path must remain inside the NOVA workspace.")
    return candidate


def app_executable(alias: str) -> str | None:
    from shutil import which

    key = alias.strip().lower()
    if key not in APP_COMMANDS:
        raise ValueError("Application is not in the NOVA allow-list.")
    for command in APP_COMMANDS[key]:
        candidate = which(command)
        if candidate:
            return candidate

    if sys.platform == "win32":
        roots = [Path(os.environ.get("PROGRAMFILES", "C:/Program Files"))]
        local = os.environ.get("LOCALAPPDATA")
        if local:
            roots.append(Path(local) / "Programs")
            roots.append(Path(local))
        fixed = {
            "chrome": [Path(os.environ.get("PROGRAMFILES", "C:/Program Files")) / "Google/Chrome/Application/chrome.exe",
                       Path(os.environ.get("PROGRAMFILES(X86)", "C:/Program Files (x86)")) / "Google/Chrome/Application/chrome.exe"],
            "blender": [root / "Blender Foundation/Blender 4.0/blender.exe" for root in roots],
            "unity-hub": [root / "Unity Hub/Unity Hub.exe" for root in roots],
            "code": [root / "Microsoft VS Code/Code.exe" for root in roots],
        }
        for path in fixed.get(key, []):
            if path.exists():
                return str(path)
    return None


class NovaHandler(BaseHTTPRequestHandler):
    server_version = f"NOVA-Agent/{__version__}"
    token = ""

    def log_message(self, fmt: str, *args: object) -> None:
        # Avoid logging Authorization headers or request bodies.
        sys.stderr.write("[NOVA] " + (fmt % args) + "\n")

    def _json(self, status: int, payload: dict[str, object]) -> None:
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def _authorized(self) -> bool:
        header = self.headers.get("Authorization", "")
        supplied = header[7:] if header.startswith("Bearer ") else None
        return token_matches(self.token, supplied)

    def _body(self) -> dict[str, object]:
        size = int(self.headers.get("Content-Length", "0"))
        if size < 0 or size > 64 * 1024:
            raise ValueError("Request body is too large.")
        raw = self.rfile.read(size) if size else b"{}"
        data = json.loads(raw.decode("utf-8"))
        if not isinstance(data, dict):
            raise ValueError("JSON body must be an object.")
        return data

    def do_GET(self) -> None:
        path = urlparse(self.path).path
        if path == "/health":
            self._json(200, {"ok": True, "name": "NOVA Windows Agent", "version": __version__})
            return
        if not self._authorized():
            self._json(401, {"ok": False, "error": "Unauthorized"})
            return
        try:
            if path == "/v1/capabilities":
                self._json(200, {
                    "ok": True, "host": platform.platform(), "python": platform.python_version(),
                    "workspace": str(WORKSPACE), "unity_editors": find_unity_editors(),
                    "features": ["app-launch", "browser-open", "workspace-list", "unity-discovery", "unity-open"],
                })
            elif path == "/v1/connectors":
                self._json(200, {"ok": True, "connectors": detect_connectors()})
            elif path == "/v1/apps":
                apps = []
                for alias in APP_COMMANDS:
                    executable = app_executable(alias)
                    apps.append({"id": alias, "available": bool(executable), "path": executable})
                self._json(200, {"ok": True, "apps": apps})
            elif path == "/v1/unity/editors":
                self._json(200, {"ok": True, "editors": find_unity_editors()})
            elif path == "/v1/unity/mcp/status":
                with MCP_LOCK:
                    connected = MCP_SESSION is not None and MCP_SESSION.process.poll() is None
                    self._json(200, {"ok": True, "connected": connected, "tool_count": len(MCP_TOOLS),
                                     "cli": find_unity_cli()})
            elif path == "/v1/unity/mcp/tools":
                with MCP_LOCK:
                    if MCP_SESSION is None or MCP_SESSION.process.poll() is not None:
                        self._json(409, {"ok": False, "error": "Unity MCP is not connected. Connect first."})
                    else:
                        self._json(200, {"ok": True, "tools": MCP_TOOLS})
            elif path == "/v1/files":
                target = resolve_workspace_path()
                entries = []
                for item in sorted(target.iterdir(), key=lambda p: (not p.is_dir(), p.name.lower()))[:200]:
                    try:
                        entries.append({"name": item.name, "directory": item.is_dir(),
                                        "size": item.stat().st_size if item.is_file() else None})
                    except OSError:
                        continue
                self._json(200, {"ok": True, "workspace": str(WORKSPACE), "entries": entries})
            else:
                self._json(404, {"ok": False, "error": "Route not found"})
        except (OSError, ValueError) as exc:
            self._json(400, {"ok": False, "error": str(exc)})

    def do_POST(self) -> None:
        global MCP_SESSION, MCP_TOOLS
        if not self._authorized():
            self._json(401, {"ok": False, "error": "Unauthorized"})
            return
        path = urlparse(self.path).path
        try:
            data = self._body()
            if path == "/v1/unity/mcp/connect":
                executable = find_unity_cli()
                if not executable:
                    self._json(404, {"ok": False, "error": "Unity CLI was not found on PATH. Install/configure Unity CLI and the Unity Pipeline package first."})
                    return
                client = MCPStdioClient(executable)
                try:
                    handshake = client.initialize()
                    tools = client.list_tools()
                except Exception as exc:
                    client.close()
                    self._json(502, {"ok": False, "error": "Unity MCP connection failed: " + str(exc),
                                     "diagnostics": client.stderr_tail[-8:]})
                    return
                with MCP_LOCK:
                    if MCP_SESSION is not None:
                        MCP_SESSION.close()
                    MCP_SESSION = client
                    MCP_TOOLS = tools
                self._json(200, {"ok": True, "connected": True, "server_info": handshake.get("serverInfo", {}),
                                 "tool_count": len(tools), "tools": tools})
            elif path == "/v1/unity/mcp/disconnect":
                with MCP_LOCK:
                    if MCP_SESSION is not None:
                        MCP_SESSION.close()
                    MCP_SESSION = None
                    MCP_TOOLS = []
                self._json(200, {"ok": True, "connected": False})
            elif path == "/v1/unity/mcp/call":
                if data.get("confirm_execution") is not True:
                    self._json(403, {"ok": False, "error": "Tool execution requires explicit user confirmation."})
                    return
                tool_name = str(data.get("name", ""))
                arguments = data.get("arguments", {})
                if not tool_name or not isinstance(arguments, dict):
                    raise ValueError("A tool name and JSON object arguments are required.")
                with MCP_LOCK:
                    client = MCP_SESSION
                    known_tools = {str(tool.get("name")) for tool in MCP_TOOLS}
                if client is None or client.process.poll() is not None:
                    self._json(409, {"ok": False, "error": "Unity MCP is not connected."})
                    return
                if tool_name not in known_tools:
                    self._json(404, {"ok": False, "error": "Tool is not in the connected Unity MCP tool list."})
                    return
                result = client.call_tool(tool_name, arguments)
                self._json(200, {"ok": True, "tool": tool_name, "result": result})
            elif path == "/v1/apps/launch":
                alias = str(data.get("app", "")).lower()
                executable = app_executable(alias)
                if not executable:
                    self._json(404, {"ok": False, "error": f"{alias} was not detected on this PC"})
                    return
                subprocess.Popen([executable], cwd=str(WORKSPACE), close_fds=True)
                self._json(200, {"ok": True, "message": f"Opened {alias}", "app": alias})
            elif path == "/v1/browser/open":
                url = str(data.get("url", ""))
                if not is_safe_web_url(url):
                    raise ValueError("Only valid HTTP or HTTPS URLs are allowed.")
                webbrowser.open(url, new=2)
                self._json(200, {"ok": True, "message": "Browser open request sent", "url": url})
            elif path == "/v1/unity/open":
                project = resolve_workspace_path(str(data.get("project", "")))
                if not project.is_dir() or not (project / "Assets").is_dir() or not (project / "ProjectSettings").is_dir():
                    raise ValueError("The selected folder is not a Unity project (Assets and ProjectSettings are required).")
                editors = find_unity_editors()
                if not editors:
                    self._json(404, {"ok": False, "error": "No Unity Hub Editor installation was detected."})
                    return
                editor = Path(editors[0]["path"])
                subprocess.Popen([str(editor), "-projectPath", str(project)], cwd=str(project), close_fds=True)
                self._json(200, {"ok": True, "message": "Unity launch request sent", "project": str(project),
                                 "editor": editors[0]["version"]})
            else:
                self._json(404, {"ok": False, "error": "Route not found"})
        except (OSError, ValueError, json.JSONDecodeError) as exc:
            self._json(400, {"ok": False, "error": str(exc)})


def main() -> None:
    parser = argparse.ArgumentParser(description="NOVA local companion agent")
    parser.add_argument("--host", default=None, help="Bind address (default 127.0.0.1)")
    parser.add_argument("--port", type=int, default=8765)
    parser.add_argument("--lan", action="store_true", help="Allow trusted LAN devices to connect (bind 0.0.0.0)")
    args = parser.parse_args()

    if not 1024 <= args.port <= 65535:
        parser.error("Port must be between 1024 and 65535.")
    host = args.host or ("0.0.0.0" if args.lan else "127.0.0.1")
    if host == "0.0.0.0" and not args.lan:
        parser.error("Use --lan to bind to all interfaces.")

    token = load_or_create_token()
    ensure_workspace()
    NovaHandler.token = token
    server = ThreadingHTTPServer((host, args.port), NovaHandler)
    print(f"NOVA Agent {__version__} listening on {host}:{args.port}")
    print(f"Workspace: {WORKSPACE}")
    print(f"Pairing token: {token}")
    if args.lan:
        print("LAN mode enabled. Use only on a trusted private network; do not port-forward this port.")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\nStopping NOVA Agent...")
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
