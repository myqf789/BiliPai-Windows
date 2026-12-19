<div align="center">

<img src="docs/images/233娘.jpeg" height="84" alt="BiliPai" />

# BiliPai for Windows 10 (`v0.11.8-win10`)

**Lightweight Windows 10 x64 desktop port of BiliPai built with Kotlin Multiplatform & Compose Multiplatform**

[简体中文 / Bilingual](README.md) · [English](README_EN.md)

[![Desktop CI](https://github.com/myqf789/BiliPai-Windows/actions/workflows/DesktopCI.yml/badge.svg?branch=feat%2Fwin10-kmp-desktop)](https://github.com/myqf789/BiliPai-Windows/actions/workflows/DesktopCI.yml)
![Kotlin Multiplatform](https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Platform](https://img.shields.io/badge/Platform-Windows%2010%20x64-0078D6?style=flat-square&logo=windows&logoColor=white)
![Version](https://img.shields.io/badge/Release-v0.11.8--win10-34C759?style=flat-square)
![License](https://img.shields.io/badge/License-GPL--3.0-FF3B30?style=flat-square)

</div>

A Windows 10 x64 desktop port of [BiliPai](https://github.com/jay3-yy/BiliPai) built with **Kotlin Multiplatform (KMP)** and **Compose Multiplatform Desktop**, focused on low memory/CPU overhead, zero-copy video rendering, and native desktop integration.

![BiliPai 主窗口——液态玻璃改版（开发中）](docs/assets/bilipai-main-window.png)

## Highlights / 核心特性

- **Zero-Copy Video Playback**：基于 `libmpv` 实现 Win32 原生 `HWND` 零拷贝视频嵌入（`vo=gpu`, `gpu-api=d3d11`, `hwdec=d3d11va/dxva2`），支持运行时热切换 Anime4K GLSL 超分着色器，并在「听视频」或托盘后台模式下执行 `vid=no` / `vo=null` 释放显存。
- **GPU-Composited Danmaku**：采用 `libass` ASS/OSD 管线在 GPU 内合成弹幕，避免播放期间 Compose UI 高频重组。
- **Native Windows 10 UX**：支持无边框 Aero Snap 贴靠与边缘缩放、Win10 DWM 深浅色主题与液态玻璃材质、系统托盘驻留、SMTC 系统媒体控制与可执行文件同级 `data/` 便携存储（Win32 DPAPI 本地加密会话）。
- **AI Notes & Sandboxed Extensions**：支持视频时间戳笔记与 AI 总结草稿、空降助手（SponsorBlock）、标签屏蔽词过滤，以及基于 QuickJS 隔离沙盒的 `.bpx` / `.bilipai.js` / `.bp` / `.bpskin` 扩展生态。

## Architecture / KMP 模块架构

```mermaid
flowchart LR
    DESK[":desktopApp (Win10 JVM 21 + jlink)"] --> FEAT[":shared-feature (Compose KMP UI & Routes)"]
    FEAT --> DS[":design-system (Miuix / Liquid Glass)"]
    FEAT --> CP[":core-player (libmpv Win32 HWND)"]
    FEAT --> DM[":danmaku-engine (Parser + libass OSD)"]
    FEAT --> CD[":core-data (OkHttp / Room KMP / DataStore)"]
    FEAT --> PSDK[":plugin-sdk (QuickJS .bpx Sandbox)"]
```

## Release Assets / 发布文件

可在 [GitHub Releases](../../releases) 下载预编译安装包（均已内置 `jlink` 精简运行时、原生解码库与 Anime4K 着色器）：

- `BiliPai-0.11.8.msi` — Windows 10 x64 安装包
- `BiliPai-Win10-x64-portable.zip` — 免安装便携版压缩包（配置与缓存默认保存在同级 `data/` 目录）
- `SHA256SUMS.txt` — 安装包 SHA-256 校验值清单

## Build & Run / 从源码构建

### Prerequisites / 环境要求

- **JDK 21**（推荐 Temurin 21）
- **Windows 10 x64**（推荐 1903 / 22H2+）
- 从源码运行视频播放与打包前，请将原生依赖 `libmpv-2.dll` 与 `vulkan-1.dll` 放置于 `desktopApp/native/win-x64/` 目录。

### Gradle Commands / 常用命令

```bash
# Run desktop client
./gradlew :desktopApp:run

# Run desktop tests (unit + offscreen Compose rendering checks)
./gradlew :desktopApp:desktopTest

# Package Windows MSI installer or portable ZIP
./gradlew :desktopApp:packageMsi
./gradlew :desktopApp:packagePortableZip
```

## Documentation & Community / 文档与贡献

- **Architecture & Migration Matrix**：[MIGRATION_MATRIX.md](MIGRATION_MATRIX.md) · [docs/](docs/)
- **Contributing & Security**：[CONTRIBUTING.md](CONTRIBUTING.md) · [SECURITY.md](SECURITY.md) · [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)
- **License**：本项目基于 [GPL-3.0](LICENSE) 开源（衍生自上游项目 [jay3-yy/BiliPai](https://github.com/jay3-yy/BiliPai)）。
