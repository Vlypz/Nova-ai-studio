"""Capability detection for the initial connector catalogue."""

from __future__ import annotations

import os
import shutil
import sys
from pathlib import Path


CATALOG = [
    ("unity-mcp", "Unity MCP", "Game Engine", "windows", "local-stdio", "Unity CLI + Unity Pipeline package"),
    ("unity-cli", "Unity CLI", "Game Engine", "windows", "local", "unity executable on PATH"),
    ("blender", "Blender", "3D & Animation", "windows", "local", "blender executable"),
    ("unreal", "Unreal Engine", "Game Engine", "windows", "local", "Unreal Editor installation"),
    ("godot", "Godot", "Game Engine", "windows", "local", "godot executable"),
    ("threejs", "Three.js", "Web 3D", "all", "library", "Node.js project dependency"),
    ("chrome", "Google Chrome", "Browser", "all", "local", "Chrome application"),
    ("firefox", "Firefox", "Browser", "all", "local", "Firefox application"),
    ("github", "GitHub", "Repository", "all", "api", "GitHub token or OAuth connection"),
    ("gmail", "Gmail", "Productivity", "android-or-web", "intent-or-oauth", "mail app or Gmail API OAuth"),
    ("android-sdk", "Android SDK", "Build Tools", "windows-or-build-host", "local-or-remote", "SDK platform + build tools"),
    ("adb", "Android Debug Bridge", "Build Tools", "windows", "local", "adb executable"),
    ("gradle", "Gradle", "Build Tools", "windows", "local", "gradle executable"),
    ("python", "Python", "Programming", "windows", "local", "Python interpreter"),
    ("nodejs", "Node.js", "Programming", "windows", "local", "node executable"),
    ("vscode", "Visual Studio Code", "Programming", "windows", "local", "Code application"),
    ("visual-studio", "Visual Studio", "Programming", "windows", "local", "Visual Studio installation"),
    ("ollama", "Ollama", "AI Runtime", "windows-or-server", "local-api", "Ollama service"),
    ("openai-compatible", "OpenAI-compatible API", "AI Runtime", "all", "endpoint", "configured model endpoint"),
    ("ffmpeg", "FFmpeg", "Media", "windows", "local", "ffmpeg executable"),
    ("git", "Git", "Repository", "windows", "local", "git executable"),
    ("playwright", "Playwright", "Browser Automation", "windows", "package", "Node/Python Playwright package"),
    ("figma", "Figma", "Design", "web", "web-api", "Figma API token"),
    ("postgresql", "PostgreSQL", "Database", "windows-or-server", "service", "PostgreSQL service"),
    ("docker", "Docker", "DevOps", "windows", "local", "Docker executable/service"),
]


APP_COMMANDS = {
    "chrome": ("chrome",),
    "edge": ("msedge",),
    "firefox": ("firefox",),
    "blender": ("blender",),
    "godot": ("godot", "godot4"),
    "code": ("code",),
    "vscode": ("code",),
    "unity-hub": ("Unity Hub", "UnityHub"),
    "git": ("git",),
}


def _find_command(candidates: tuple[str, ...]) -> str | None:
    for candidate in candidates:
        found = shutil.which(candidate)
        if found:
            return found
    return None


def find_unity_editors() -> list[dict[str, str]]:
    roots = []
    for env_name in ("PROGRAMFILES", "PROGRAMFILES(X86)"):
        value = os.environ.get(env_name)
        if value:
            roots.append(Path(value) / "Unity" / "Hub" / "Editor")
    home = Path.home()
    roots.extend([
        home / "Unity" / "Hub" / "Editor",
        home / "Applications" / "Unity" / "Hub" / "Editor",
    ])

    found: list[dict[str, str]] = []
    seen: set[str] = set()
    for root in roots:
        if not root.exists():
            continue
        try:
            for editor in root.glob("*/Editor/Unity.exe"):
                resolved = str(editor.resolve())
                if resolved not in seen:
                    seen.add(resolved)
                    found.append({"version": editor.parents[1].name, "path": resolved})
        except OSError:
            continue
    return sorted(found, key=lambda item: item["version"], reverse=True)


def detect_connectors() -> list[dict[str, object]]:
    is_windows = sys.platform == "win32"
    result = []
    for cid, name, category, platform, mode, requirement in CATALOG:
        candidates = APP_COMMANDS.get(cid)
        executable = _find_command(candidates) if candidates else None
        if cid == "unity-mcp":
            editors = find_unity_editors()
            cli = shutil.which("unity")
            installed = bool(editors and cli)
            detail = "Unity Editor and Unity CLI detected; run unity pipeline install before connecting" if installed else "Requires Unity Editor and Unity CLI"
        elif cid == "unity-cli":
            installed = bool(shutil.which("unity"))
            detail = shutil.which("unity") or "Unity CLI not detected on PATH"
        elif cid == "android-sdk":
            sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
            installed = bool(sdk and Path(sdk).exists())
            detail = f"SDK path: {sdk}" if installed else "No Android SDK path detected on this host"
        elif cid == "threejs":
            installed = bool(_find_command(("node",)))
            detail = "Node.js detected; Three.js is added per web project" if installed else "Node.js not detected"
        elif cid in ("python", "nodejs", "git", "adb", "gradle", "ffmpeg", "docker"):
            command = {"python": ("python", "python3"), "nodejs": ("node",), "git": ("git",),
                       "adb": ("adb",), "gradle": ("gradle",), "ffmpeg": ("ffmpeg",),
                       "docker": ("docker",)}[cid]
            installed = bool(_find_command(command))
            detail = "Executable detected" if installed else "Executable not detected"
        elif candidates:
            installed = bool(executable)
            detail = executable or "Application not found on PATH"
        else:
            installed = False
            detail = "Requires separate account/service configuration"
        if platform == "windows" and not is_windows:
            status = "unsupported-on-host"
        else:
            status = "available" if installed else ("needs-setup" if mode not in ("api", "web-api") else "not-configured")
        result.append({
            "id": cid, "name": name, "category": category, "platform": platform,
            "mode": mode, "status": status, "detail": detail, "requirement": requirement,
        })
    return result
