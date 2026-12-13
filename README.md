<div align="center">

# BiliPai for Windows 10 (`v0.11.7-win10`)

**Lightweight Windows 10 x64 desktop port of BiliPai built with Kotlin Multiplatform & Compose Multiplatform**

[简体中文 / Bilingual](README.md) · [English](README_EN.md)

![Kotlin Multiplatform](https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Platform](https://img.shields.io/badge/Platform-Windows%2010%20x64-0078D6?style=flat-square&logo=windows&logoColor=white)
![Version](https://img.shields.io/badge/Release-v0.11.7--win10-34C759?style=flat-square)
![License](https://img.shields.io/badge/License-GPL--3.0-FF3B30?style=flat-square)

</div>

A Windows 10 x64 desktop port of [BiliPai](https://github.com/jay3-yy/BiliPai) built with **Kotlin Multiplatform (KMP)** and **Compose Multiplatform Desktop**, focused on low memory/CPU overhead, zero-copy video rendering, and native desktop integration.

![BiliPai 主窗口——液态玻璃改版（开发中）](docs/assets/bilipai-main-window.png)

## Highlights / 核心特性

- **Zero-Copy Video Playback**：基于 `libmpv` 实现 Win32 原生 `HWND` 零拷贝视频嵌入（`vo=gpu`, `gpu-api=d3d11`, `hwdec=d3d11va/dxva2`），支持运行时热切换 Anime4K GLSL 超分着色器，并在「听视频」或托盘后台模式下执行 `vid=no` / `vo=null` 释放显存。
- **GPU-Composited Danmaku**：采用 `libass` ASS/OSD 管线在 GPU 内合成弹幕，避免播放期间 Compose UI 高频重组。
- **Native Windows 10 UX**：支持无边框 Aero Snap 贴靠与边缘缩放、Win10 DWM 主题适配、系统托盘驻留、SMTC 系统媒体控制与可执行文件同级 `data/` 便携存储。
- **Modular KMP Architecture**：共享 `:core-data`（OkHttp / Retrofit / Room KMP / DataStore KMP）、`:core-player`、`:danmaku-engine`、`:plugin-sdk` 与 `:shared-feature` 模块（当前主开发分支：`feat/win10-kmp-desktop`）。

## Release Assets / 发布文件

可在 [GitHub Releases](../../releases) 下载预编译安装包（均已内置 `jlink` 精简运行时、原生解码库与 Anime4K 着色器）：

- `BiliPai-0.11.7.msi` — Windows 10 x64 安装包
- `BiliPai-Win10-x64-portable.zip` — 免安装便携版压缩包（配置与缓存默认保存在同级 `data/` 目录）

## Build & Run / 从源码构建

### Prerequisites / 环境要求

- **JDK 21**
- **Windows 10 x64**（推荐 1903 / 22H2+）
- 从源码运行播放与打包前，请将原生依赖 `libmpv-2.dll` 与 `vulkan-1.dll` 放置于 `desktopApp/native/win-x64/` 目录。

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

## Documentation & License / 文档与协议

- **Architecture & Migration Notes**：见根目录 [MIGRATION_MATRIX.md](MIGRATION_MATRIX.md) 及 [docs/](docs/)。
- **License**：本项目基于 [GPL-3.0](LICENSE) 开源（衍生自上游项目 [jay3-yy/BiliPai](https://github.com/jay3-yy/BiliPai)）。
