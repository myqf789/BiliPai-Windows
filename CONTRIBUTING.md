# Contributing to BiliPai-Windows

Thank you for your interest in contributing to **BiliPai-Windows**. This repository maintains the Windows 10 x64 Kotlin Multiplatform (KMP) and Compose Multiplatform Desktop port of BiliPai.

## Development Prerequisites

- **JDK 21** (Temurin 21 recommended)
- **Windows 10 x64** (1903 / 22H2+)
- Native runtime libraries placed under `desktopApp/native/win-x64/` when testing live video playback or building installers locally:
  - `libmpv-2.dll`
  - `vulkan-1.dll`

## Building & Testing Locally

Run commands from the repository root:

```bash
# Launch the desktop client
./gradlew :desktopApp:run

# Run desktop unit and offscreen rendering tests
./gradlew :desktopApp:desktopTest

# Build Windows distributions
./gradlew :desktopApp:packageMsi
./gradlew :desktopApp:packagePortableZip
```

## Architecture & Guidelines

Before submitting changes, please keep these project constraints in mind:

1. **Module Boundaries**: Keep shared business and UI logic in KMP modules (`:core-data`, `:core-player`, `:danmaku-engine`, `:design-system`, `:plugin-sdk`, `:shared-feature`) and Windows-specific Win32/JNA/`libmpv` integration inside `:desktopApp` or `desktopMain` source sets.
2. **Windows 10 Compatibility**: Guard any Win32 or DWM calls with OS build checks and fallbacks; do not depend on Windows 11-only backdrop APIs.
3. **Low Overhead**:
   - Keep video playback on the native `libmpv` Win32 `HWND` zero-copy path (`d3d11` / `d3d11va`) and `libass` GPU-composited danmaku.
   - Avoid unnecessary background polling or infinite idle animations in Compose screens.
   - Keep local configs, databases, caches, and downloads rooted in portable `data/` paths by default.

See [MIGRATION_MATRIX.md](MIGRATION_MATRIX.md) for detailed module mapping and architecture notes.

## Pull Request Checklist

- Target the `feat/win10-kmp-desktop` branch.
- Ensure `:desktopApp:compileKotlinDesktop` and relevant `desktopTest` suites pass.
- Keep commits focused and clearly describe user-facing or architectural changes.
- Respect the project's [GPL-3.0 License](LICENSE).
