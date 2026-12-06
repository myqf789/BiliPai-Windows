## BiliPai for Windows 10 (`v0.11.7-win10`)

A lightweight Windows 10 x64 desktop port of BiliPai built with **Kotlin Multiplatform (KMP)** and **Compose Multiplatform Desktop**, focused on low memory/CPU overhead and native desktop integration.

### Highlights / 核心特性
- **Zero-Copy Video Playback**: Native Win32 `HWND` embedding via `libmpv` (`vo=gpu`, `gpu-api=d3d11`, `hwdec=d3d11va/dxva2`) with runtime Anime4K GLSL shaders and audio-only listen mode (`vid=no`, `vo=null`).
- **GPU-Composited Danmaku**: `libass` ASS/OSD rendering pipeline to avoid per-frame UI recomposition during playback.
- **Native Windows 10 UX**: Borderless Aero Snap & edge resizing, Win10 DWM theme compatibility, system tray, SMTC media controls, and portable `data/` storage.
- **Modular KMP Architecture**: Shared core data (`OkHttp`, `Retrofit`, Room KMP, DataStore KMP), player engine abstraction, danmaku engine, and plugin SDK under `feat/win10-kmp-desktop`.

### Release Assets / 发布文件
- `BiliPai-0.11.7.msi` — Windows 10 x64 Installer (snapshot build)
- `BiliPai-Win10-x64-portable.zip` — Portable Windows 10 x64 archive with bundled JRE
- `libmpv-2.dll`, `vulkan-1.dll`, `SHA256SUMS.txt` — Native playback libraries (place under `desktopApp/native/win-x64/` when building from source)

### Source & License / 源码与协议
- **Branch**: `feat/win10-kmp-desktop` (commit `348e38a6d`)
- **Documentation**: See `MIGRATION_MATRIX.md` and `SWARM_HANDOFF_ARCHIVE.md` for architecture and build instructions.
- **License**: GPL-3.0 (derived from [BiliPai](https://github.com/jay3-yy/BiliPai))
