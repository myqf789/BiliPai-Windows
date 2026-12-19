<div align="center">

<img src="docs/images/233娘.jpeg" height="84" alt="BiliPai" />

# BiliPai for Windows 10 (`v0.11.9-win10`)

**A lightweight Windows 10 x64 desktop client for BiliBili built with Kotlin Multiplatform & Compose Desktop**

[简体中文 / Bilingual](README.md) · [English](README_EN.md)

[![Desktop CI](https://github.com/myqf789/BiliPai-Windows/actions/workflows/DesktopCI.yml/badge.svg?branch=feat%2Fwin10-kmp-desktop)](https://github.com/myqf789/BiliPai-Windows/actions/workflows/DesktopCI.yml)
![Kotlin Multiplatform](https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Platform](https://img.shields.io/badge/Platform-Windows%2010%20x64-0078D6?style=flat-square&logo=windows&logoColor=white)
![Version](https://img.shields.io/badge/Release-v0.11.9--win10-34C759?style=flat-square)
![License](https://img.shields.io/badge/License-GPL--3.0-FF3B30?style=flat-square)

</div>

A Windows 10 x64 desktop port of [BiliPai](https://github.com/jay3-yy/BiliPai), built with **Kotlin Multiplatform (KMP)** and **Compose Multiplatform Desktop** with an emphasis on low memory/CPU overhead and native Windows integration.

![BiliPai main window — liquid-glass redesign (in development)](docs/assets/bilipai-main-window.png)

## Highlights

- **Zero-Copy Video Playback**: Embeds a native Win32 `HWND` via `libmpv` (`vo=gpu`, `gpu-api=d3d11`, `hwdec=d3d11va/dxva2`), supports runtime Anime4K GLSL shaders, and releases video/GPU resources (`vid=no`, `vo=null`) in audio-only listen mode or tray background mode.
- **GPU-Composited Danmaku**: Uses the `libass` ASS/OSD pipeline for GPU danmaku compositing so playback does not trigger high-frequency UI recomposition.
- **Native Windows 10 UX**: Borderless Aero Snap and edge resizing, Win10 DWM theme and Liquid Glass support, system tray integration, Windows SMTC media controls, and portable `data/` storage protected with Win32 DPAPI.
- **AI Notes & Sandboxed Extensions**: Timestamped video notes with AI summary drafts, SponsorBlock integration, tag keyword filtering, and an isolated QuickJS extension runtime supporting `.bpx`, `.bilipai.js`, `.bp`, and `.bpskin` packages.

## Architecture

```mermaid
flowchart LR
    DESK[":desktopApp (Win10 JVM 21 + jlink)"] --> FEAT[":shared-feature (Compose KMP UI & Routes)"]
    FEAT --> DS[":design-system (Miuix / Liquid Glass)"]
    FEAT --> CP[":core-player (libmpv Win32 HWND)"]
    FEAT --> DM[":danmaku-engine (Parser + libass OSD)"]
    FEAT --> CD[":core-data (OkHttp / Room KMP / DataStore)"]
    FEAT --> PSDK[":plugin-sdk (QuickJS .bpx Sandbox)"]
```

## Release Assets

Prebuilt packages are available on [GitHub Releases](../../releases) (both bundle a minimized `jlink` JRE, native playback libraries, and Anime4K shaders):

- `BiliPai-0.11.9.msi` — Windows 10 x64 installer
- `BiliPai-Win10-x64-portable.zip` — Portable Windows 10 x64 archive storing configs and caches in a local `data/` folder
- `SHA256SUMS.txt` — SHA-256 checksums for release packages

## Build & Run

### Prerequisites

- **JDK 21** (Temurin 21 recommended)
- **Windows 10 x64** (1903 / 22H2+)
- Place `libmpv-2.dll` and `vulkan-1.dll` under `desktopApp/native/win-x64/` before running live playback or packaging from source.

### Commands

```bash
# Run desktop client
./gradlew :desktopApp:run

# Run desktop tests (unit + offscreen Compose rendering checks)
./gradlew :desktopApp:desktopTest

# Package MSI installer or portable ZIP
./gradlew :desktopApp:packageMsi
./gradlew :desktopApp:packagePortableZip
```

## Documentation & Community

- **Architecture & Migration Matrix**: [MIGRATION_MATRIX.md](MIGRATION_MATRIX.md) · [docs/](docs/)
- **Contributing & Security**: [CONTRIBUTING.md](CONTRIBUTING.md) · [SECURITY.md](SECURITY.md) · [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)
- **License**: Licensed under [GPL-3.0](LICENSE) (derived from [jay3-yy/BiliPai](https://github.com/jay3-yy/BiliPai)).
