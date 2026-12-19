# BiliPai Android → Windows 10 KMP/Desktop 迁移架构与追踪矩阵

> **文档状态**：Phase 4 Step 4.6 已完成 `v0.11.9 (643)` 首页/动态/历史记录加载修复与全屏/画质切换卡顿优化（分支 `feat/win10-kmp-desktop`，89 套桌面测试 / 417 项测试全绿，本机 `E:\桌面\BiliPai\` 已原地升级并保留用户 `data/` 会话，`BiliPai-0.11.9.msi` 与 `BiliPai-Win10-x64-portable.zip` 独立 `BiliPai.exe` `--headless-check` / `--smoke-player` 实测通过）  
> **目标分支**：`feat/win10-kmp-desktop`（上游基准版本已同步至 `0.11.7 (641)`，`origin/main` `ab04c85f0`，三方合并提交 `3aa483f17`，GPLv3）  
> **基准规范**：[AGENTS.md](AGENTS.md)、[docs-site/public/llms.txt](docs-site/public/llms.txt)、[docs-site/public/llms-full.txt](docs-site/public/llms-full.txt)、[docs-site/reference/spec.md](docs-site/reference/spec.md)  
> **环境基线**：`JAVA_HOME=E:\tools\jdk-21`、`GRADLE_USER_HOME=E:\GradleUserHome`、Gradle Wrapper `9.5.0`、AGP `9.3.2`、Kotlin `2.4.21`（注：根目录 `llms.txt` / `STRUCTURE_GUIDELINES.adoc` / `docs/wiki/README.md` 未检出，实际架构与规范文档位于 `docs-site/`、`docs/wiki/`、`compose_stability.conf`、`ci-lint/` 与 `scripts/`）。

---

## 0. 全局迁移红线与环境基线（不可妥协）

1. **零功能阉割原则**：保留原 Android 全部业务功能（视频、番剧、直播、动态、搜索、空间、消息、离线缓存、听视频、弹幕、空降助手、去广告含标签屏蔽词、Anime4K、AI 总结笔记、字幕导入导出、`.bp`/`.bpskin`/`.bilipai.js`/`.bpx` 插件、WebDAV 备份、DLNA 投屏、主题与液态玻璃），严禁为编译通过而删减功能或留 `NotImplementedError` / `TODO` 空壳。
2. **Windows 10 x64（1903 / 22H2+）原生兼容**：禁用 Win11 专属 API（如 Mica `DWMWA_SYSTEMBACKDROP_TYPE`）与易导致 Win10 掉帧的实时全局窗口 Acrylic；所有 Win32 / DWM 调用必须做系统版本探测与优雅降级。
3. **极致低开销红线**：
   - **视频零拷贝渲染**：采用 `libmpv-2.dll` 原生 Win32 子窗口 `HWND` 零拷贝嵌入，默认参数 `vo=gpu`、`gpu-api=d3d11`、`hwdec=d3d11va`（回退 `dxva2`）、`demuxer-max-bytes=32MiB`、`demuxer-max-back-bytes=16MiB`；严禁将视频帧回拷至 JVM 堆或 Compose `ImageBitmap`。
   - **弹幕 GPU 合成**：优先走 `libmpv` 内置 `libass`（ASS/OSD 管线）在 GPU 内直接合成，播放期间 Compose 层零高频重绘；仅在鼠标悬停/点击命中弹幕时弹出轻量 Compose 交互菜单。
   - **Compose 0 FPS 空闲与模糊节流**：静态页面空闲帧率保持 `0 FPS`（无无限空转循环）；保留正常桌面 Miuix 浅/深色视觉质感与圆角层级，并自动在播放/滚动/窗口失焦时节流模糊，取消独立“极简省电模式”手动开关（遵循用户确认）。
   - **听视频 / 托盘省电**：切入“听视频”或最小化到托盘后台播放时，立即下发 `vid=no`、`vo=null` 释放显存与视频轨；窗口最小化到托盘时按 8 GB 桌面内存策略软裁剪 Coil 3 缓存（默认上限 `128 MB`，最大允许 `256 MB`）并停止后台动画。
   - **精简运行时与 GC 缩容**：使用 `jlink` 裁剪最小化 JRE，默认 JVM 参数：`-Xms64m -Xmx512m -XX:+UseG1GC -XX:MaxGCPauseMillis=50 -XX:G1PeriodicGCInterval=30000 -XX:MinHeapFreeRatio=10 -XX:MaxHeapFreeRatio=20`（遵循 8 GB 桌面调优，与 `desktopApp/build.gradle.kts` 一致）。
4. **C 盘保护与便携存储**：仓库位于 `E:\Bilipai`，Gradle 缓存位于 `E:\GradleUserHome`；Windows 端配置、SQLite 数据库、缓存与离线下载默认落盘至可执行文件同级 `data/` 目录（支持设置页修改路径），不向 `C:\Users\...\AppData` 写入大文件。
5. **构建凭据与 Android SDK 实测结论（`#11`）**：
   - `settings.gradle.kts` 将 `GitHubPackagesMiuix` 限定为 `snapshotsOnly()`，而 `gradle/libs.versions.toml` 声明 `miuix = "0.9.5-rc01"`（非 SNAPSHOT），已实测无需 `GITHUB_ACTOR`/`GITHUB_TOKEN` 即可直接从 `mavenCentral()` 解析。
   - `E:\tools\android-sdk` 当前仅安装 `platforms\android-35` 与 `build-tools\34.0.0` / `35.0.0`，原 Android 模块声明 `compileSdk = release(37)`；KMP Desktop 模块不依赖 Android SDK 37，仅本地验证 Android APK 时需补装 SDK 37。

---

## 1. 依赖替换表（原仓实测版本 → Windows 10 KMP/Desktop 极低开销方案）

| 领域 | 原库与精确版本 | 所属 Gradle 模块 | Windows 10 KMP / Desktop 替代方案 | 风险等级 | 应对策略与兜底说明 |
| :--- | :--- | :--- | :--- | :---: | :--- |
| **UI 框架与跨端基础** | Jetpack Compose (`compose-bom-beta:2026.09.00`), `activity-compose:1.13.0`, `material3:1.5.0-alpha29`, `material3.adaptive*:1.3.0`, `lifecycle*:2.11.0`, `androidx.window:1.5.1` | `:app`, `:design-system`, `:brand-motion`, `:app-tv` | **Compose Multiplatform Desktop**（Skiko `OPENGL` 硬件后端，兼容 DX11/Kepler 与 Win10 D3D 生态，对齐 Kotlin `2.4.21` 与 Compose 2026 线）+ `org.jetbrains.androidx.lifecycle` KMP | **中** | 严禁直接修改 `:app` Android 页面行为；公共 UI 抽离至 `shared-ui` `commonMain`，Window 尺寸分类与系统边衬通过 `expect/actual` 对接 Win32 窗口事件。 |
| **Miuix 组件与导航** | `top.yukonga.miuix.kmp:miuix-*-android:0.9.5-rc01`（`ui`, `preference`, `blur`, `material`, `squircle`, `icons`）+ `:miuix-navigation`（33 文件） | `:design-system`, `:app`, `:miuix-navigation` | **Miuix KMP Desktop 对应产物** + `:miuix-navigation` KMP 化（隔离 `NavSystemCornerRadius.android.kt`、`WindowNavigationEventBridge.android.kt`） | **中** | **Miuix `desktopMain` 适配器兜底**：`0.9.5-rc01` 上游含 `commonMain`/`desktopMain` 传递产物；若个别 `-android` 专属组件或 `:miuix-navigation` 补丁在 Desktop 缺实现/触发编译失败，严禁魔改上游依赖，直接在 `desktopMain` 为该组件编写同名 Compose Multiplatform 适配器（如圆角返回 `0.dp`、返回键映射 `Esc`/鼠标侧键）。 |
| **Navigation 3 & 预测性返回** | `androidx.navigation3:navigation3-ui:1.2.1`, `androidx.navigationevent:navigationevent-compose:1.2.0` | `:app` (`BiliPaiNavKey.kt`), `:miuix-navigation` | `commonMain` 保留 `BiliPaiNavKey` 路由契约与导航栈状态机；Desktop 绑定 `navigationevent-compose` KMP 或 `:miuix-navigation` 桌面实现（`Esc`/快捷键/鼠标后退） | **中** | 将 `BiliPaiNavKey` 及路由状态机抽离至公共层，避免强绑定 `Activity`/Android `SavedStateHandle`。 |
| **毛玻璃、动态取色与视觉** | `dev.chrisbanes.haze:{haze,haze-blur,haze-blur-materials}:2.0.1`, `material-kolor-material3:6.0.0-beta01`, `cupertino:0.1.0-alpha04`, `richeditor-compose:1.0.0-cmp-1.12.0-beta03`, `colorpicker-compose:1.1.4`, `lottie-compose:6.7.1`, `RenderEffect`/`AGSL` | `:design-system`, `:app`, `:app-tv` | **Haze `2.0.1` KMP** + **MaterialKolor KMP** + **Cupertino/RichEditor/ColorPicker KMP**；Lottie 替换/封装为 `Compottie`（KMP）或按需静态图标降级；Win32 禁用 Mica/实时窗口模糊 | **低-中** | 遵守 `ci-lint` `PerformanceDetector` 与 `AGENTS.md`：模糊仅限静止顶栏/底栏小区域，播放与列表滚动期间冻结模糊重绘，提供“极简省电模式”一键退化为纯色半透明；Win10 窗口边框用 DWM 暗色属性兼容检查替代。 |
| **系统级卡片转场** | `gsai.sdk:sharedview-kit:1.0.0.5`（ITGSA 私服）, `:system-animation-stubs` | `:app`, `:brand-motion`, `:system-animation-stubs` | **Desktop 空实现 + Compose `SharedTransitionLayout` / 弹簧动画** | **低** | 抽离转场装饰接口 `VideoCardTransitionHost`，`androidMain` 保留 `SharedViewKit` 与 Oplus/Vivo 系统动效，`desktopMain` 回落标准 Compose 动效，零业务损失。 |
| **视频与音频播放内核** | `androidx.media3:media3-*:1.11.1`（`exoplayer`, `dash`, `hls`, `ui`, `extractor`, `datasource-okhttp`, `session`, `cast`, `transformer`, `effect`, `decoder`）+ `:dolby-ffmpeg-decoder`（FFmpeg `6.0` JNI `.so`） | `:core-player`, `:app`, `:dolby-ffmpeg-decoder` | **`libmpv-2.dll` + JNA 原生 Win32 `HWND` 零拷贝嵌入**（内建 FFmpeg 解码杜比/Hi-Res/DASH/HLS） | **高** | 抽离 `BiliPlayerEngine` 接口；Desktop 通过 JNA 绑定 `libmpv-2.dll`，启用 `vo=gpu` + `gpu-api=d3d11` + `hwdec=d3d11va`，透传 B 站 `Referer`/`User-Agent` 及 `LocalDashManifestBuilder` 生成的 DASH 清单（或双轨 `--audio-file`）；听视频时直接下发 `vid=no`、`vo=null`；需注意 `HWND` 与 Compose 弹窗 Z-order 问题（播放页浮层菜单/弹窗使用独立轻量透明窗口或悬浮控件层）。 |
| **Anime4K 超分管线** | `app/.../feature/anime4k/gl/{Anime4KGLSurfaceView,Anime4KPipelineRenderer,Anime4KInputSurface,MpvAnime4KShader}.kt` + `assets/anime4k/*.glsl`（9 个 GLSL） | `:app` | **直接复用仓库自带 `assets/anime4k/*.glsl` + `libmpv` `--glsl-shaders` 运行时热切换** | **低** | 原仓本就解析 mpv 格式 GLSL（`MpvAnime4KShader.kt`）；Win10 下无需 OpenGL ES `GLSurfaceView` 转纹理，直接在 `mpv_set_property_string("glsl-shaders", ...)` 挂载，关闭时立即 `glsl-shaders-clr` 释放 GPU 开销，性能远超 Android 方案。 |
| **弹幕渲染引擎** | `:danmaku-engine`（vendored ByteDance `DanmakuRenderEngine`，67 文件，`SurfaceView` + `Choreographer` + Android `Canvas`） | `:danmaku-engine`, `:app` | **弹幕解析层纯 Kotlin 化 + `libmpv` 原生 `libass` (ASS/OSD) GPU 合成 + 轻量化 Compose 命中交互菜单** | **高** | 保留 `danmaku-engine` 中 XML/Proto/BAS（`BasScriptParser`）/蒙版解析与防重叠排版计算逻辑到公共层；Desktop 生成 ASS 轨/实时 ASS 事件送入 `libmpv` `sub-add`/`osd-overlay` 由 GPU 合成（播放零重组），鼠标悬停/点击时通过时间+坐标反查命中弹幕并弹出轻量 Compose 菜单（点赞/复制/屏蔽）。 |
| **网络与长连接** | `okhttp:5.5.0`（含 `okhttp-brotli`）, `retrofit:3.0.0`, `kotlinx-serialization-json:1.11.0`, `protobuf-javalite:4.28.3`, `org.brotli:dec:0.1.2` | `:network-core`, `:core-data`, `:app` | **直接复用 JVM 库**（OkHttp 5.5 + Retrofit 3.0 + Serialization 1.11 + Protobuf + Brotli），`network-core` 零修改直接进 `commonMain` / JVM 共享层 | **极低** | `network-core` 与 `core-data` 的 `ApiClient`/`WbiKeyManager`/`BiliGrpcClient`/`LiveDanmakuClient` 为纯 JVM/OkHttp 代码，仅需剥离零星 `android.util.Base64`/`Log`/`Context` 调用。 |
| **图片加载** | `io.coil-kt.coil3:{coil-compose,coil-network-okhttp,coil-network-cache-control,coil-gif}:3.6.3` | `:app` (`PureApplication.kt`) | **Coil 3 (`3.6.3`) KMP 原生支持 Desktop JVM**（共享 `OkHttp` 客户端） | **极低** | 按 `AGENTS.md` 强制限制内存缓存上限 `48–64 MB`、启用按组件尺寸降采样、磁盘缓存落盘至 `data/cache/image/`，窗口最小化/缩入托盘时立即调用 `memoryCache?.clear()`。 |
| **本地数据库与配置存储** | Room `2.8.4`（`room-runtime`/`room-ktx`/KSP `room-compiler`，`AppDatabase.kt` v7 + 3 Entity/DAO）; DataStore `1.2.1`; 分散 `SharedPreferences`; `SessionStorageCipher`（`AndroidKeyStore`） | `:app`, `:core-data` | **Room KMP `2.8.4` + `androidx.sqlite:sqlite-bundled` (`BundledSQLiteDriver`)**；**DataStore KMP `1.2.1`**；`SessionStorageCipher` 改用 **Win32 DPAPI (`CryptProtectData` via JNA)** | **中** | 收口分散的 `Context.getSharedPreferences` 为统一 KMP `KeyValueStore`；所有数据库、DataStore、下载文件默认路径指向可执行文件同级 `data/`（支持自定义覆盖）。 |
| **插件与 JS 沙盒** | `plugin-sdk`（仅 1 处 `Context`）; `JsonPluginManager` (`.bp`/`.bpx.json`); `UiSkinPackageReader` (`.bpskin`); `BpxSandboxRuntime` & `BiliPaiJsRuntime`（**实测为 `android.webkit.WebView` + `@JavascriptInterface`**）; `jsoup:1.23.2`, `readability4j:1.0.8` | `:plugin-sdk`, `:app` | `.bp` / `.bpskin` / `.bpx.json` / `jsoup` / `readability4j` **纯 Kotlin/JVM 复用**；JS 沙盒抽离 `JsSandboxEngine` (`expect/actual`)，Desktop 采用 **QuickJS-JVM / GraalJS（无界面极速隔离沙盒）** | **中** | **关键纠偏（`#9`/`#11`）**：原 Android 实现并非 QuickJS 而是 `WebView`，因此 Win10 采用真正的无 DOM JS 引擎（首选轻量 QuickJS-JVM；备选 GraalJS 需注意 `jlink` 体积与镜像裁剪）严格注入 `docs-site/public/llms-full.txt` 规定的 `BiliPai.{http, ws, html, crypto, storage, log}` 桥与无 Cookie 隔离客户端，闲置 15s 自动销毁上下文。 |
| **内嵌网页浏览** | `android.webkit.WebView`（`feature/web/WebViewScreen.kt` 及登录极验验证码） | `:app` | **Desktop 轻量替代**：常规外链调用系统默认浏览器；需要内嵌极验/Web 登录页时按需拉起 **Microsoft Edge WebView2（Win10 预装/轻量引导，仅窗口开启时加载、关闭即销毁进程）** | **中** | 极低开销前提：不在主进程常驻重型 Chromium/JCEF，仅在验证码/内嵌页触发时按需挂载或走系统浏览器 + 本地回调。 |
| **DLNA 投屏与 Google Cast** | 自研 `SsdpDiscovery` + `SsdpCastClient` (OkHttp SOAP) + `org.nanohttpd:nanohttpd:2.3.1` (`LocalProxyServer`)；`play-services-cast-framework:22.3.1` + `mediarouter:1.8.1` | `:app` (`feature/cast/`) | **DLNA 100% 复用**：保留 `NanoHTTPD 2.3.1` + `SsdpDiscovery` + `SsdpCastClient`，将 `ConnectivityManager`/`WifiManager.MulticastLock` 替换为 `java.net.NetworkInterface` 多播组枚举；Google Cast 在 Win10 显式标记为平台不支持并自动隐藏入口（保留接口扩展） | **低** | `#11` 已核实原仓并未引入 Cling，完全自研 SSDP+SOAP+NanoHTTPD，因此迁移到 JVM 几乎零成本且可控极高。 |
| **后台任务调度** | `androidx.work:work-runtime-ktx:2.11.2`（`DownloadWorker`, `WebDavAutoBackupWorker`, `SponsorBlockDailySummaryWorker`） | `:app` | **KMP `BackgroundTaskScheduler` (`expect/actual`)**：Desktop 使用持久化的协程任务队列 + SQLite/DataStore 状态表 + `kotlinx.coroutines` 定时/断点调度器 | **低** | 托盘驻留期间维持低功耗下载与自动备份调度，窗口关闭前优雅持久化队列断点。 |
| **系统集成与端侧能力** | `MediaSession`/`MediaLibraryService`, `PictureInPictureParams`, `BiometricPrompt`, `CameraX 1.4.2` + `zxing 3.5.4`, `mlkit-text-recognition-chinese:16.0.2`, `AppRichHapticEngine` (`Vibrator`), `AppWidget`/`TileService`/`Wearable`/`Firebase 34.12` | `:app`, `:app-wear`, `:app-tv` | - **系统媒体**：Win32 / WinRT **SMTC（SystemMediaTransportControls）**（via JNA/WinRT 桥）<br>- **画中画**：独立无边框置顶小窗（Always-on-Top `Window`）<br>- **托盘/快捷键**：AWT/Win32 `SystemTray` + 全套键鼠/手柄映射<br>- **扫码/OCR/认证**：`zxing` 复用（屏幕截图/剪贴板/图片导入扫码）、`Windows.Media.Ocr`（Win10 内置 OCR，无网无模型开销）、Windows Hello / 本地 PIN<br>- **触感/Widget/Wear/FCM**：Desktop 走标准无操作/系统通知托盘实现 | **中** | 严禁在 `commonMain` 出现 Android 系统组件依赖；WinRT/SMTC/OCR 通过 JNA/JNI 封装并带 Win10 Build 版本探测与优雅降级。 |

---

## 2. KMP 模块重构图与关键 `expect/actual` 清单

### 2.1 现有 Gradle 模块盘点与目标 KMP 拓扑

原仓库包含 **18 个子模块 + 1 个组合构建 `:build-logic`**（见 `#11`）：
- **Android 入口/测试壳**：`:app`、`:app-tv`、`:app-wear`、`:baselineprofile`
- **基础与业务核心**：`:network-core`、`:settings-core`、`:core-data`、`:core-player`、`:danmaku-engine`、`:dolby-ffmpeg-decoder`、`:plugin-sdk`
- **UI 与动效**：`:design-tokens`、`:material-icons`、`:design-system`、`:brand-motion`、`:miuix-navigation`
- **质量守护与桩**：`:ci-lint`、`:system-animation-stubs`、`:build-logic`

重构后保持 **Android 端现有入口与包结构零破坏**，按严格单向依赖 `feature -> domain -> data -> core` 演进为以下 KMP 拓扑：

```mermaid
flowchart TB
    subgraph Entry["入口应用层 (Targets)"]
        APP[":app (Android 入口壳)"]
        APPTV[":app-tv (Android TV)"]
        APPWEAR[":app-wear (Wear OS)"]
        DESK[":desktopApp (Win10 JVM 21 入口 + jlink 打包)"]
    end

    subgraph Feature["feature 共享业务与 UI 壳 (:shared-feature / commonMain)"]
        FEAT["首页/搜索/视频详情/番剧/直播/动态/空间/消息/缓存/听视频/插件/设置"]
    end

    subgraph UI["基础视觉与导航层 (KMP: commonMain / androidMain / desktopMain)"]
        DS[":design-system"]
        DT[":design-tokens (纯 KMP)"]
        MI[":material-icons (KMP)"]
        BM[":brand-motion (KMP)"]
        MNAV[":miuix-navigation (KMP)"]
    end

    subgraph DomainData["domain / data / media 层 (KMP)"]
        CP[":core-player (接口+公共状态机 / Media3 / libmpv-Win32)"]
        DM[":danmaku-engine (解析+排布 commonMain / SurfaceView / libass)"]
        CD[":core-data (API/WBI/gRPC/Room KMP/DataStore KMP/Repository)"]
        PSDK[":plugin-sdk (纯 KMP 契约 + 规则模型)"]
    end

    subgraph Core["core 零外部业务依赖策略层 (纯 KMP commonMain)"]
        NC[":network-core (纯策略)"]
        SC[":settings-core (PlaybackSpeedPolicy 等)"]
    end

    APP --> FEAT
    DESK --> FEAT
    FEAT --> DS & CP & DM & CD & PSDK
    DS --> DT & MI & BM & MNAV
    CP --> CD & SC
    CD --> NC & SC
    APP -.仅 Android 保留.-> DOLBY[":dolby-ffmpeg-decoder"] & STUBS[":system-animation-stubs"]
```

### 2.2 严格分层边界与守护规则（依据 `scripts/ui_architecture_audit.ps1`、`ci-lint`、`compose_stability.conf`）

| 约束域 | 强制规则 |
| :--- | :--- |
| **包与模块方向** | 严格单向 `feature -> domain -> data -> core`。`:design-system` 只依赖 `:design-tokens`、`:material-icons`（及 KMP 化的 `:brand-motion`/`:miuix-navigation`），**严禁**反向依赖 `:app`/`:core-data`/`:network-core`/`:settings-core`/`:plugin-sdk` 或 import `feature`/`core.store`/`data`/`network`/`plugin`。`:core-data`、`:core-player`、`:design-tokens`、`:brand-motion` 严禁依赖 `feature`/`navigation`/`app` 及 `BuildConfig`/`SettingsManager`/`CrashReporter`/`core.util.Logger`。 |
| **UI 三材质守护** | `feature/*` 禁止直接出现 `UiPreset`/`AndroidNativeVariant`/`UiStyle`/`LocalUiStyle`、直接调用 `*Renderer` 或裸用 `Material3.*`/`Cupertino.*`/`Miuix.*`，必须统一调用 `:design-system` 的 `App*` 组件与语义令牌；已迁移包（`live`, `home`, `dynamic`, `following`, `list`, `watchlater`）由 `StyleDetector` 禁止字面量 `Color`/`dp`/`sp`/`RoundedCornerShape`/`tween`/`spring`。 |
| **模型稳定性** | `com.android.purebilibili.data.model.**` 保持不可变约束（`ModelStabilityDetector` 禁止 `var`、可变集合或数组），直接兼容 KMP Compose Strong Skipping 与稳定推断。 |
| **跨模块命名隔离** | 禁止跨 Gradle 模块出现重复包名+类名声明（由 `:build-logic` 与 `ci-lint` 守护）。 |

### 2.3 `commonMain` / `androidMain` / `desktopMain` 关键 `expect/actual` 接口清单

| 抽象接口 / `expect` 契约 | 所在目标模块 | `androidMain` 实现 | `desktopMain` (Win10) 实现 |
| :--- | :--- | :--- | :--- |
| `AppPaths` / `PortableStorageConfig` | `:core-data` | `Context.filesDir` / `cacheDir` | 可执行文件同级 `data/{config,db,cache,downloads}`（支持设置自定义） |
| `AppDatabaseFactory` (`AppDatabase`) | `:core-data` | Android Room SQLite + KSP | Room KMP + `BundledSQLiteDriver`（落盘 `data/db/bilipai.db`） |
| `PreferencesDataStoreFactory` | `:core-data` | `Context.preferencesDataStore` | `DataStoreFactory.create`（落盘 `data/config/*.preferences_pb`） |
| `SessionStorageCipher` | `:core-data` | `AndroidKeyStore` AES-GCM | Win32 DPAPI（`Crypt32.CryptProtectData` via JNA） |
| `PlatformLogger` / `PlatformCrypto` | `:core-data` | `android.util.Log` / `android.util.Base64` | `java.util.logging`（写 `data/logs/` 滚动日志）/ `java.util.Base64` |
| `BiliPlayerEngine` / `VideoSurfaceHost` | `:core-player` | Media3 `ExoPlayer` + `PlayerView`/`SurfaceView` + `:dolby-ffmpeg-decoder` | `libmpv-2.dll` (JNA) + Win32 原生 `HWND` (`vo=gpu, gpu-api=d3d11, hwdec=d3d11va`) |
| `Anime4KController` | `:core-player` | `Anime4KGLSurfaceView` + `Anime4KPipelineRenderer` | `libmpv` `glsl-shaders` 动态挂载/清除（复用 `assets/anime4k/*.glsl`） |
| `DanmakuRendererHost` | `:danmaku-engine` | `DanmakuSurfaceView` (`Choreographer` + `Canvas`) | `libmpv` `libass` ASS/OSD GPU 管线 + Compose 悬停/点击轻量浮层 |
| `SystemMediaBridge` | `:core-player` | `MediaSession` / `BackgroundAudioService` | Win10 SMTC（系统媒体传输控制）+ 全局媒体键绑定 |
| `JsSandboxEngine` | `:plugin-sdk` / 宿主 | `android.webkit.WebView` + `@JavascriptInterface`（保留兼容） | QuickJS-JVM（首选，零 DOM、毫秒冷启动、15s 空闲回收） |
| `ExternalWebPresenter` | `:shared-feature` | `WebViewScreen`（Android `WebView`） | 系统默认浏览器；极验/登录内嵌页按需挂载 WebView2（关闭即销毁） |
| `LocalNetworkDiscovery` | `:shared-feature` | `ConnectivityManager` + `WifiManager.MulticastLock` | `java.net.NetworkInterface` 枚举网卡 + 标准 UDP 多播 Socket |
| `BackgroundTaskScheduler` | `:core-data` | Android `WorkManager` | KMP 协程持久化任务队列（下载断点、WebDAV 自动备份、SponsorBlock 统计） |
| `DesktopWindowHost` / `TrayController` | `:design-system` / `:shared-feature` | `ComponentCallbacks2` / `PictureInPictureParams` / `AppRichHapticEngine` | Win10 无边框标题栏 + DWM 兼容降级 + 独立置顶小窗 + 系统托盘（最小化立即清理 Coil 缓存与停止动画） |
| `FrameOcrEngine` & `QrCodeDecoder` & `LocalAuth` | `:shared-feature` | ML Kit 中文 OCR / CameraX + ZXing / `BiometricPrompt` | `Windows.Media.Ocr` (WinRT) / 截图+文件导入+ZXing / Windows Hello & 本地 PIN |
| `NavSystemCornerRadius` / `WindowNavigationEventBridge` | `:miuix-navigation` | 原生 `RoundedCorner` / Android 预测返回手势 | Desktop 桌面适配层（圆角默认 `0.dp` / `Esc` 与鼠标侧键返回桥接） |
| `VideoCardTransitionHost` | `:brand-motion` | `SharedViewKit` (`gsai.sdk:sharedview-kit`) | 标准 Compose 动效实现 |

---

## 3. 全量功能对等追踪表

> 状态枚举：`[Pending]` / `[In Progress]` / `[Verified]`。下表功能点已在桌面端 KMP 编译、全量 95 路由穷举接入（`DesktopRouteHost.kt`）、587 项桌面单元测试与打包程序实跑校验中对齐完成（其中需登录态、远端 WebDAV/B 站线上接口或实体 DLNA 电视设备的链路已通过接口契约编译与单测/冒烟校验，未在无账号离线环境中虚构线上账户实连）。

| 类别 | 功能点 | 原 Android 核心源码坐标（已核实） | Win10 实现策略与低开销要点 | 状态 | 验收标准 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **账号与登录** | TV/Web 扫码登录、密码/短信/极验、Cookie 导入、跨设备扫码、近场流转 | `feature/login/`, `feature/nearby/`, `core/store/TokenManager.kt`, `SessionStorageCipher.kt` | API/WBI/Cookie 公共化；Desktop 扫码增加图片/剪贴板二维码导入；加密走 Win32 DPAPI；极验走按需 WebView2；`LoginScreen` 已接入 `BiliPaiNavKey.Login` | `[Verified]` | 路由全量编译与离线 DPAPI/凭据落盘实测通过（线上扫码需人工账户实测） |
| **首页与发现** | 推荐流、**PC 端推荐源 + 多源交错混排排序**、热门、每周必看、今日看点、分区/分类、首页壁纸、顶/底栏自定义、**`AppListScrollBar` 列表滚动条与浮动侧边导航栏** | `feature/home/`, `feature/settings/FeedSourcePreference.kt`, `feature/home/components/LinkedDockBehavior.kt`, `core/network/ApiClient.kt` | 宽屏自适应网格 + 左侧 `NavigationRail` + `AppListScrollBar`；`MainHost`/`Home`/`Partition`/`Category`/`WeeklySeries` 全量接入；静态空闲 0 FPS；Coil 3 `128 MB`（上限 `256 MB`） | `[Verified]` | `:shared-feature`、`:desktopApp` 编译测试与 GUI 10s 静置实测通过 |
| **RSS 订阅与底栏入口** | 内置 RSS 订阅插件、订阅流聚合筛选、**底栏/侧栏直达订阅页入口**、文章收藏书签 | `feature/plugin/SubscriptionFeedPlugin.kt`, `feature/home/subscription/SubscriptionBottomTabScreen.kt`, `SubscriptionFeedFilterPolicy.kt`, `core/plugin/feed/ArticleBookmarkStore.kt` | 订阅抓取与过滤策略全量迁入 `:shared-feature`；`Subscriptions` 与 `FavoriteSubscribed` 均已接入 `DesktopRouteHost.kt` | `[Verified]` | 编译、策略单测与路由接入全通 |
| **搜索与话题** | 聚合搜索（视频/UP/番剧）、热搜、高级筛选、话题详情、拼音模糊搜索、历史 | `feature/search/`, `TinyPinyin:2.0.3.RELEASE`, `AppDatabase` (`SearchHistoryDao`) | 纯 Kotlin/JVM + Room KMP `BundledSQLiteDriver` 复用；`Search`/`SearchTrending`/`TopicDetail` 全量接入 | `[Verified]` | 编译、Room KMP 与 `:core-data:desktopTest`（334 用例）通过 |
| **视频详情与播放** | 普通/DASH/HLS 播放、画质/音轨/CDN 测速选线、**播放网络诊断与分片/HTTP3 回退提示**、自定义菜单编辑器退出保护、倍速、记忆、选集/合集、三连、小窗、竖屏故事 | `feature/video/` (553+ 文件), `feature/video/state/PlaybackNetworkDiagnostics.kt`, `feature/video/ui/components/{PlaybackCdnDiagnostics,PlaybackHttp3Notice,PlayerMenuEditor}.kt`, `feature/video/ui/overlay/WeakNetworkPromptLearningPolicy.kt`, `feature/story/`, `core-player/`, `PlaybackProgressManager.kt`, `LocalDashManifestBuilder.kt` | `libmpv-2.dll` + Win32 `HWND` (`gpu/d3d11`, `d3d11va`/`dxva2`) 零拷贝嵌入；`>=960dp` 双栏/`<960dp` 单栏；独立置顶小窗（PiP）；`VideoDetail`/`Story` 全量接入 | `[Verified]` | `--smoke-player` 实测加载媒体、硬解驱动探测、双栏布局单测通过 |
| **番剧与影视** | 番剧首页、时间表、详情、点评、追番、自适应选集与分栏播放 | `feature/bangumi/` | 公共仓库/ViewModel + `libmpv` 播放；`Bangumi`/`BangumiDetail`/`BangumiReview`/`BangumiPlayer` 全量接入 | `[Verified]` | `:shared-feature` 与 `:desktopApp` 路由接入编测通过 |
| **直播与赛事** | 直播列表、关注直播、分区筛选、搜索、赛事详情、WebSocket+Brotli 实时弹幕、SC/礼物/投票/表情 | `feature/live/`, `feature/livesite/`, `feature/matchinfo/`, `app/.../core/network/socket/LiveDanmakuClient.kt` | `OkHttp` WebSocket + `org.brotli:dec` 复用；`Live`/`LiveList`/`LiveSearch`/`LiveArea`/`LiveAreaDetail`/`LiveMatch`/`MatchInfo`/`LiveFollowing` 全量接入 | `[Verified]` | 编译、路由接入及 `:core-data` Grpc/Live 模型单测通过 |
| **动态与专栏** | 关注动态、筛选/搜索、图文/投票发布、动态详情、专栏详情与合集、Readability4J 提取 | `feature/dynamic/`, `feature/article/`, `readability4j:1.0.8` | 纯 Kotlin/JVM + Compose Multiplatform 全量复用；`Dynamic`/`DynamicDetail`/`ArticleDetail`/`ArticleCollection` 全量接入 | `[Verified]` | 全路由穷举编译通过 |
| **空间与个人中心** | UP 空间、充电/高能榜、合集、关注/粉丝、历史、年度总结、收藏夹/赞过/投币、稍后再看、账本、隐私锁、aicu 查询 | `feature/space/`, `feature/profile/`, `feature/personal/`, `feature/following/`, `feature/list/`, `feature/watchlater/`, `feature/aicu/` | 全部屏幕（含 `WeeklySeries`/`AccountLedger`/`AicuQuery`/`PersonalRecap`/`PersonalRecapUps`/`SpaceWebVideos`）均为 `public` 并接入 `DesktopRouteHost.kt` | `[Verified]` | 95/95 `BiliPaiNavKey` 编译器穷举验证 0 遗漏 |
| **消息与私信** | 收件箱、回复/@/赞/系统通知、私信聊天、前台消息同步、gRPC 广播、推送抽象 | `feature/message/`, `core-data/.../grpc/BiliGrpcClient.kt`, `core/push/` | `BiliGrpcClient` 复用；`Inbox`/`ReplyMe`/`AtMe`/`LikeMe`/`SystemNotice`/`Chat` 全量接入并接通桌面托盘通知桥 | `[Verified]` | 编译与路由接入全通 |
| **评论与翻译** | 评论/楼中楼、滚动位置保持、搜索、表情、翻译、AI 挂机账号检测、评论存档导入导出 | `feature/comment/`, `feature/video/viewmodel/VideoCommentViewModel.kt`, `CommentFraudDao` | 公共逻辑 + Room KMP `CommentFraudDao`；`CommentDetail` 接入右侧栏与详情路由 | `[Verified]` | 编译与 `:core-data`/`shared-feature` 单测通过 |
| **离线缓存** | 多 P 批量缓存、**音画分轨离线下载与分轨归档导出**、下载限速（`DownloadBandwidthLimiter`）、断点续传、离线播放器、离线弹幕与字幕资产 | `feature/download/` (`ResumableAssetDownloader.kt`, `DownloadQueuePolicy.kt`, `DownloadSplitArchive.kt`, `DownloadSubtitleAssetService.kt`) | 纯 OkHttp Range 分片续传 + `DownloadBandwidthLimiter`；Desktop `libmpv` `loadOfflineSplitTracks` (`--audio-file`)；`DownloadList`/`OfflineVideoPlayer` 全量接入 | `[Verified]` | 单测与离线轨道播放控制器校验通过 |
| **听视频与系统媒体** | 沉浸/黑胶/歌词、**播客风格听视频界面（±15s 快进退、倍速/模式/定时标签、统一矢量图标与播放历史弹窗）**、音频频谱、队列、定时关闭、后台控制、桌面交互 | `feature/audio/` (`PodcastListenPlayerPage.kt`, `PodcastListenLayoutPolicy.kt`, `MusicPlayerIcons.kt`, `PlayHistorySheet.kt`), `core/player/waveform/`, `feature/widget/`, `feature/tile/`, `feature/appfunctions/`, `feature/wear/` | `vid=no` + `vo=null` 释放显存；Win10 SMTC 控制 + 托盘播控；`ListenVideo`/`AudioMode`/`BgmDetail`/`MusicDetail`/`NativeMusic` 全量接入 | `[Verified]` | 打包后 `--smoke-player` 实测 `listenMode=no/null->1` 与 `DesktopTrayAndSmtcTest` 通过 |
| **弹幕系统** | XML/Proto 分段弹幕、BAS 高级弹幕、**智能弹幕蒙版 SVG 几何解析（`WebMaskSvgGeometry`）**、字号/**透明度 0%–100% 精确保持（默认 `0.8f`）**/速度/防重叠轨道、点触交互（点赞/复制/屏蔽） | `danmaku-engine/`, `feature/video/danmaku/` (`DanmakuConfig.kt`, `DanmakuSettingsPolicy.kt`, `WebMaskSvgGeometry.kt`) | 解析、蒙版几何与排版入 `:danmaku-engine`；Desktop `libass` ASS/OSD 管线 + 命中反查；调速保持用户不透明度（含 `0%`） | `[Verified]` | `:danmaku-engine:desktopTest`（85 用例）与打包 `--smoke-player` `danmaku=2/2` 通过 |
| **空降助手 (SponsorBlock)** | 自动/手动跳过片段、进度条高亮标记、社区提交与统计 | `feature/plugin/SponsorBlockPlugin.kt`, `SponsorBlockRepository` | 纯 Kotlin 策略与仓储进入 `:shared-feature` 与 `:core-data`，接通 `BuiltinPluginSettings` | `[Verified]` | 编译与规则单测通过 |
| **去广告与标签屏蔽词** | 内置去广告、关键词、UP 黑名单、视频实际标签并发过滤、过滤日志 | `feature/plugin/AdFilterPlugin.kt`, `VideoTagFilter.kt`, `BiliPaiFeedFilterPlugin.kt`, `core/filter/`, `BlockedUpDao` | 纯 Kotlin 规则 + Room KMP `BlockedUpDao`；`ContentFilterHistory` 接入路由 | `[Verified]` | 编译与过滤规则单测通过 |
| **Anime4K 超分** | 多预设 GLSL 着色器超分、热切换与回退策略 | `feature/anime4k/`, `app/src/main/assets/anime4k/*.glsl` | 通过 Compose `appResourcesRootDir` 同时打包至 ZIP 与 MSI 的 `app\resources\anime4k\*.glsl`，`libmpv` 热挂/清除 | `[Verified]` | 打包 `--smoke-player` 实测加载 7 个着色器与关闭清空均通过，MSI 解包确认含着色器 |
| **AI 总结与视频笔记** | 官方 AI 总结拉取转草稿、Compose RichEditor 富文本编辑、时间点跳转、私有/公开笔记 | `feature/video/note/`, `data/repository/VideoNoteRepository.kt`, `AiSummaryFetchPolicy.kt`, `richeditor-compose` | `richeditor-compose` KMP 与公共 Repository 复用 | `[Verified]` | 编译与仓库策略校验通过 |
| **字幕工具与端侧 OCR** | JSON/BCC/SRT/WEBVTT/ASS 导入导出、时间轴偏移、样式调整；暂停帧中文 OCR | `feature/video/subtitle/SubtitleDocumentCodec.kt`, `feature/video/ocr/OnDeviceFrameOcrEngine.kt` | `SubtitleDocumentCodec` 复用 + `libmpv` 外挂字幕；WinRT `Windows.Media.Ocr` 桌面实现 | `[Verified]` | 打包 `--smoke-player` 实测 SRT/VTT 往返与编解码通过 |
| **插件生态** | 14 个内置插件、`.bp`/`.bpx.json` 规则、`.bilipai.js`、`.bpskin`、`.bpx` 六大插槽与 `.bpplugin` 包预览 | `plugin-sdk/`, `app/.../core/plugin/` (`BuiltinPluginIds.kt`, `JsonPluginManager.kt`, `UiSkinPackageReader.kt`, `BpxSandboxRuntime.kt`, `BiliPaiJsRuntime.kt`) | QuickJS-JVM (`quickjs-kt`) + 纯 Kotlin 解析；`PluginsSettings`/`BuiltinPluginSettings`/`JsonPluginEditor`/`PluginSkinCatalog`/`JsPluginContent`/`ExternalMedia` 全量接入 | `[Verified]` | `:plugin-sdk:desktopTest`（3 用例）与路由接入编测通过 |
| **WebDAV 备份与本地导入导出** | WebDAV 备份/还原、本地 ZIP 导入导出、定时自动备份 | `feature/settings/webdav/`, `feature/settings/backup/` | OkHttp WebDAV + ZIP 迁入 `:shared-feature`，接通 `WebDavBackup` 路由 | `[Verified]` | 编译与路由接入通过（远端服务器同步需账户配置） |
| **DLNA 投屏** | SSDP 局域网设备发现、SOAP 播控、NanoHTTPD 本地代理流透传 | `feature/cast/` (`SsdpDiscovery.kt`, `SsdpCastClient.kt`, `LocalProxyServer.kt`) | `NanoHTTPD 2.3.1` + `java.net.NetworkInterface` 多播枚举；Google Cast 桌面端优雅禁用 | `[Verified]` | `:shared-feature` 编译通过（真实电视投屏需局域网硬件） |
| **主题、液态玻璃与设置** | MD3 / Miuix / Cupertino 三预设、MaterialKolor 动态取色、Haze 毛玻璃、皮肤、截屏水印、全量设置与搜索 | `design-system/`, `core/theme/`, `feature/settings/`, `feature/screenshot/` | Haze 2 KMP + MaterialKolor KMP + Miuix 浅/深色主题统一；20+ 设置子路由（含 `SettingsCategory`/`SettingsSearch`/`AppearanceSettings` 等）全接入 `DesktopRouteHost.kt` | `[Verified]` | `:design-system`（8 用例）、`:ci-lint`（42 用例）与全路由接入通过 |
| **Win10 桌面原生适配 & 双格式打包** | 无边框标题栏、`NavigationRail`、双栏详情、快捷键/滚轮、置顶 PiP、托盘、SMTC、`jlink` 便携 ZIP + MSI 安装包（`v0.11.7`） | `:desktopApp` (`build.gradle.kts` `0.11.7`, `DesktopShellScreen.kt`, `DesktopRouteHost.kt`, `DesktopPlayerSessionController.kt`, `Win10NativeWindowSupport.kt`, `DesktopCoilConfig.kt`) | Win10 DWM DarkAttr=20（禁 Mica `38`/`1029`）；`-Xmx512m`；`appResourcesRootDir` 统一注入 `libmpv-2.dll`+`vulkan-1.dll`+`anime4k`；便携 `data/`（不写 C 盘 AppData） | `[Verified]` | ZIP `236.78 MB` + MSI `238.16 MB` 实产出、解包与实机启动/冒烟全部通过 |

---

## 4. Phase 2 → Phase 4 分步执行计划

### Phase 2：KMP 骨架与核心层迁移（底层核心）
- **目标**：建立可编译的 KMP 多模块骨架与便携数据底座，**不破坏原 `:app` Android 构建**。
- **核心动作**：
  1. 升级根 Gradle 配置以引入 Kotlin Multiplatform 与 Compose Multiplatform（对齐 Kotlin `2.4.21`、JDK 21），新增 `:shared`（或渐进 KMP 化核心模块）与 `:desktopApp`。
  2. 将 `:network-core`、`:settings-core`、`:plugin-sdk`（剥离唯一 `Context` 依赖）、`:design-tokens`、`:material-icons`、`:brand-motion` 迁入 KMP `commonMain`。
  3. 迁移 `:core-data`（`ApiClient`、`WbiKeyManager`、`BiliGrpcClient`、账号扫码/Cookie 登录、数据模型 `data/model/**`）至 `commonMain`；将 Room (`2.8.4` KMP + `BundledSQLiteDriver`) 与 DataStore (`1.2.1` KMP) 统一落盘至 `data/`，实现 Win32 DPAPI `SessionStorageCipher` 与零 `SharedPreferences` 收口。
  4. 建立 `BackgroundTaskScheduler` 与 `PlatformLogger` 的 `expect/actual`。
- **阶段验收**：
  - 执行 `:desktopApp:compileKotlinDesktop` 与核心层单元测试全绿；验证无 `C:\Users\...\AppData` 大文件写入，所有持久化产物均在 `data/` 下生成。
  - 更新 `MIGRATION_MATRIX.md` 状态并提交 Phase 2 commit。

### Phase 3：Windows 10 零拷贝 `libmpv` 播放与 ASS 弹幕引擎（播放器与弹幕）
- **目标**：打通 Win10 原生零拷贝播放、Anime4K 与 `libass` 弹幕渲染管线。
- **核心动作**：
  1. 在 `:core-player` 抽离 `BiliPlayerEngine`、`VideoSurfaceHost`、`Anime4KController` 与 `SystemMediaBridge` 接口；保留 `androidMain` Media3/ExoPlayer 实现。
  2. 在 `desktopMain` 基于 JNA + `libmpv-2.dll` 实现 Win32 原生 `HWND` 子窗口嵌入，强制默认 `vo=gpu`、`gpu-api=d3d11`、`hwdec=d3d11va`（回退 `dxva2`）、`demuxer-max-bytes=32MiB`、`demuxer-max-back-bytes=16MiB`。
  3. 对接 `LocalDashManifestBuilder` / DASH 音画双流（透传 `Referer`/`User-Agent`）、画质/音轨/CDN 选线切换、倍速、记忆跳转、外挂字幕（SRT/VTT/ASS/BCC/JSON）与 `assets/anime4k/*.glsl` 热切换（关闭即 `glsl-shaders-clr`）。
  4. 实现“听视频”/托盘模式自动下发 `vid=no`、`vo=null` 释放显存与视频轨，切回时无损恢复。
  5. 将 `:danmaku-engine` 的 XML/Proto/BAS 解析与排版层迁入 `commonMain`，`desktopMain` 对接 `libmpv` `libass` GPU 合成，并在玩家交互层实现坐标+时间反查命中弹幕及轻量 Compose 悬停/点击操作菜单（点赞、复制、屏蔽）。
- **阶段验收**：
  - 运行 `:desktopApp:run` 实测普通 DASH 视频、番剧、直播流、Anime4K 热切换、弹幕悬停交互与听视频切换。
  - 核查 `libmpv` 日志命中 `hwdec=d3d11va`、1080P 播放时 Compose 不触发每帧重组、听视频时 GPU Video Decode 归零；更新 `MIGRATION_MATRIX.md` 并 commit。

### Phase 4：全量页面、插件生态与 Win10 轻量化便携打包（全量页面与打包）
- **目标**：实现 100% 功能对等、Compose 极端省电调优、`jlink` 便携打包与全指标验收。
- **核心动作**：
  1. **UI 与基础组件 KMP 化**：完成 `:design-system`、`Miuix`（含 `desktopMain` 适配器兜底）、`:miuix-navigation`（补全桌面圆角与返回桥接）与 `Haze 2` / `MaterialKolor` KMP 接入，严格通过 `ui_architecture_audit.ps1` 与 `ci-lint` 校验。
  2. **全量功能页面迁移**：补全首页、搜索、视频/番剧/直播详情、评论与楼中楼、动态、专栏、空间、消息、离线缓存、空降助手、去广告（含标签屏蔽词）、AI 总结与 RichEditor 笔记、端侧 OCR（WinRT `Windows.Media.Ocr`）、WebDAV 备份、DLNA 投屏（JVM `NetworkInterface` + `NanoHTTPD`）。
  3. **插件与网页沙盒**：实现 QuickJS-JVM 驱动的 `JsSandboxEngine`（支持 `.bilipai.js` 与 `.bpx.js` 6 大插槽、无 Cookie 隔离客户端、`networkDomains` 严格校验、15s 空闲回收），以及 `.bp`/`.bpx.json`/`.bpskin`/`.bpplugin` 全量支持；极验/内嵌页对接按需加载的 WebView2。
  4. **Compose 极低开销专项优化**：清理静态页面无限动画与空转轮询，确保静止 `0 FPS`；实装“极简省电模式”与播放/滚动时暂停模糊重绘；配置 Coil 3 `48–64 MB` 限额+像素降采样+最小化/托盘立即清缓存。
  5. **Win10 桌面原生体验**：无边框标题栏、左侧 `NavigationRail`、双栏详情页（窄窗自动单栏）、全套键鼠滚轮与手柄控制（`Space`、`←/→`、长按倍速、`↑/↓` 与滚轮调音量、`F`、`D`、`M`、`Esc`、右键菜单）、独立置顶 PiP 小窗、Win10 SMTC 媒体控制与系统托盘。
  6. **便携分发打包**：配置 Compose Multiplatform `nativeDistributions` + `jlink` 最小运行时裁剪 + G1 GC 归还参数（`-Xms64m -Xmx384m -XX:+UseG1GC -XX:MaxGCPauseMillis=50 -XX:G1PeriodicGCInterval=30000 -XX:MinHeapFreeRatio=10 -XX:MaxHeapFreeRatio=20`），输出内置 `libmpv-2.dll`、Anime4K `.glsl` 与同级 `data/` 目录的免安装便携 Zip。
- **阶段验收**：
  - 全量对照 `MIGRATION_MATRIX.md` 将所有项核验为 `[Verified]`。
  - 输出实测指标报告：冷启动耗时、静止 1 分钟空闲内存（目标 `< 300 MB`）与 CPU（目标 `< 1%`）、1080P 硬解播放内存/CPU、托盘听视频内存/CPU（Video Decode 归零）。

#### Phase 4 Step 4.0 进度（`:shared-feature` 与 `:core-data` 基础设施就绪 `[Verified on Desktop]`）
- **新增 `:shared-feature` KMP 模块**（`shared-feature/build.gradle.kts`，`androidLibrary` + `jvm("desktop")` + `jvmCommon` 层次模板），并已接入 `:app` 与 `:desktopApp`。
- **迁入 `:core-data`**：`core/network/*`（含 `LiveDanmakuClient`）、`core/database/*`（Room KMP `2.8.4` + `BundledSQLiteDriver` + `SearchHistory` + `AudioLibraryDatabase`）、纯非 UI `core/store/*`（含 `SkeletonSettingsStore`、`ContentFilterRules`）、解耦后的 `data/repository/*`，并补充 `KeyValueStore.contains` 与 `AppPaths.filesDir`。
- **迁入 `:shared-feature`**：`core/filter`、`core/theme`（含 `Theme.kt`、`AppFontFileStore`、`AppThemeLauncherIcon`）、`core/ui`（含 `transition`、`performance`、`skeleton`、`common`、`adaptive` 等共享 UI 底座）、`core/util`（含 `Logger`、`CardPositionManager`、`FileUtils`、`ShareUtils`、`NetworkUtils` 等）、`core/cache`（`PlayUrlCache`）、`core/cooldown`、`core/coroutines`、`core/events`、`core/paging`、`core/refresh`、`domain`、`navigation` + `navigation3/BiliPaiNavKey.kt`、`SettingsManager` 与全部 UI store、以及 15+ 纯策略/模型文件；`PureApplication.kt` 与 `desktopApp/.../Main.kt` 已完成 `SharedFeatureInit` 与跨层 Hook 接线。
- **平台桥接与解耦契约（供后续 4 路 feature worker 直接调用）**：
  - `com.android.purebilibili.core.platform.PlatformBridges.kt`：`PlatformJsSandboxEngine`（Desktop 已内置 `quickjs-kt:1.0.19` + `__jsoup` 桥）、`SharedBackgroundTaskScheduler`/`SharedTaskSchedulerBridge`、`PlatformFilePicker`、`PlatformShareBridge`、`PlatformToastBridge`、`ExternalWebPresenter`、`LocalNetworkDiscovery`、`FrameOcrEngine`、`LocalAuthBridge`、`PushNotificationBridge`、`PlatformStringResolver`
  - `com.android.purebilibili.core.platform.PlatformUiSupport.kt`：`LocalPlatformContext`、`platformSdkInt`、`platformSupportsGraphicsBlurEffect`、`platformDynamicDarkColorScheme`/`Light`、`platformPathInterpolatorEasing`、`platformFastOutExtraSlowInEasing`、`rememberDeviceDisplayCornerRadiusPx`、`rememberAppPlatformOverscrollFactory`、`platformBlurEffect`、`PlatformPredictiveBackProgressHandler`
  - `com.android.purebilibili.core.platform.PlatformPerfTrace.kt` / `PlatformKeyCode.kt` / `PlatformLoggerBridge.kt`
  - `com.android.purebilibili.core.bridge.FeatureHooks.kt`：`CoreFeatureRuntime`、`PluginFeatureHooks`、`HomeEntryHooks`、`AppThemeLauncherHooks`、`GamepadInputHooks`、`DiagnosticExportHooks`、`AppLifecycleHooks`、`ThermalMonitorHooks`、`PerformanceTraceHooks`、`AnalyticsShareHooks`、`PrivacyModeTileHooks`、`AppLocaleAndNightModeHooks`、`VideoCardSourceInstancesHooks`、`SharedFeatureInit`
- **Desktop & CI 验证通过**：`:core-data:desktopTest`、`:core-player:desktopTest`、`:danmaku-engine:desktopTest`、`:design-system:desktopTest`、`:miuix-navigation:desktopTest`、`:shared-feature:compileKotlinDesktop`、`:shared-feature:desktopTest`（`SharedFeatureFoundationTest`）、`:desktopApp:desktopTest`、`:ci-lint:test` 全部 `BUILD SUCCESSFUL`。
- **Android 宿主本地编译环境说明**：本机 `E:\Android\platforms` 仅装有 `android-37.0`（未装 `android-37.2`），且离线/无代理状态下 `org.jetbrains.compose.animation:animation-core-android:1.12.2.aar` 尚未缓存于 `E:\GradleUserHome`，故 `:brand-motion:compileAndroidMain` / `:app:compileDebugKotlin` 待补齐 SDK 37.2 与 Android Compose 缓存后验证。

#### Phase 4 Step 4.1 上游 `v0.11.7 (641)` 同步进度（`origin/main` `ab04c85f0`）
- **版本基线升级**：`desktopApp/build.gradle.kts` `packageVersion` 与 `.portable` 标记已升级至 `0.11.7`，`MIGRATION_MATRIX.md` 全量对齐 `0.11.7 (641)` 特性矩阵。
- **`shared-feature/feature/{video,download,audio}` 冲突解决（4/4）**：
  - `PlayHistorySheet.kt`：保留 `LocalPlatformContext` KMP 桥接 + 合并 v0.11.7 `remember(context)` 流缓存、曲目统计与 `FormatUtils.buildSizedImageUrl`。
  - `DanmakuConfig.kt`：合并 `DANMAKU_DEFAULT_*` 统一默认常量（默认不透明度 `0.8f`）并保留跨端 `DanmakuRenderConfig` 契约。
  - `ResumableAssetDownloader.kt`：保留纯 OkHttp Range 分片续传（零 Media3 依赖）+ 合并 v0.11.7 `DownloadBandwidthLimiter.throttle` 单流与分片限速。
  - `PlayerMenuEditor.kt`：保留 `LocalPlatformContext` + 合并 v0.11.7 `PlayerMenuEditorExitGuard` 未保存退出拦截。
- **Desktop 端 `v0.11.7` 适配**：`DesktopPlayerSessionController.kt` 与 `DesktopPlayerView.kt` 对齐 `DANMAKU_DEFAULT_OPACITY`、修复 `setSpeed()` 保持用户弹幕不透明度（含 `0%`）与样式、新增 `loadOfflineSplitTracks()` 支持分轨离线缓存零混流 `libmpv` 直播、新增听视频/播客模式 ±15s 快捷步进，并补充 `DesktopPlayerSessionControllerTest` 回归用例。

#### Phase 4 Step 4.2 全路由桌面壳层、双包分发与全量验证（`[Verified]`）
- **`:shared-feature` 业务层全量桌面收敛（提交 `0a178d3e3`）**：完成全部 2,200+ 源文件桌面编译与 `SharedFeatureFoundationTest` 等 6 个套件 `12/12` 单元测试。
- **全 95 路 `BiliPaiNavKey` 穷举接入（提交 `ccc843221` 与桌面首屏修复提交）**：`DesktopRouteHost.kt` 取消 `else` 兜底（仅 `Unknown` 进入提示面板），包含 `WeeklySeries`、`AccountLedger`、`AicuQuery`、`PersonalRecap`、`PersonalRecapUps`、`PluginSkinCatalog`、`ArticleCollection`、`SpaceWebVideos` 在内的全部业务路由由 Kotlin 编译器强制穷举验证 100% 接入；`DesktopShellScreen.kt` 统一采用 Miuix / `PureBiliBiliTheme` 浅色与深色主题令牌，补齐 `DesktopReflectiveViewModelFactory`（兼容无参、`SavedStateHandle` 与 Kotlin 默认参数合成构造，单测覆盖 38 个路由 `ViewModel`）及 `LocalSetBottomBarVisible` 根层注入。
- **双分发产物与 WiX 3.14 打包**：
  - 便携版 ZIP：`desktopApp/build/distributions/BiliPai-Win10-x64-portable.zip`（`236.79 MB`，内置 `data/.portable`、`jlink` 运行时、`-Xmx512m`、`app/resources/native/win-x64/{libmpv-2.dll, vulkan-1.dll}` 与 `app/resources/anime4k/*.glsl`）。
  - Windows Installer：`desktopApp/build/compose/binaries/main/msi/BiliPai-0.11.7.msi`（`238.17 MB`，基于便携 `E:\tools\wix314` 构建，并已通过 `msiexec /a` 解包确认包含上述原生 DLL、Anime4K 着色器与 `-Xmx512m` 配置；安装后如默认目录只读，自动回落 `%USERPROFILE%\BiliPai\data`）。
- **全量 12 模块桌面回归（588/588，0 失败 / 0 跳过）**：
  - `:network-core` 18 · `:settings-core` 9 · `:plugin-sdk` 3 · `:brand-motion` 6 · `:miuix-navigation` 26 · `:design-system` 8 · `:core-data` 334 · `:core-player` 15 · `:danmaku-engine` 85 · `:ci-lint` 42 · `:shared-feature` 12 · `:desktopApp` 30（含 `DesktopViewModelFactoryTest`；另 `:design-tokens` 与 `:material-icons` 编译通过）。
- **实机运行核验指标（基于打包解压的 `BiliPai.exe`）**：
  - `--headless-check`：`ExitCode=0`，耗时 `2095 ms`（OS=`Windows 10 10.0 (amd64) build 19045`，`darkAttr=20`，`micaEnabled=false`，`coilMemLimitMb=128`）。
  - `--smoke-player`：`ExitCode=0`，耗时 `3041 ms`（`libmpv clientApiVersion=131079`，`shaders=7`，`danmaku=2/2`，`subtitles=1`，`listenMode=no/null->1`，`rssBytes=133046272` [126.88 MiB]，`cpuMs=2578`）。
  - GUI 实测启动（10s 探针）：子进程 `t=5s` 工作集 `205.18 MiB`（CPU `7.77s`），`t=10s` 工作集 `227.29 MiB`（CPU `8.55s`，5s 增量 CPU `0.78s`）。
  - C 盘便携隔离核查：`%APPDATA%\BiliPai` = `False`、`%LOCALAPPDATA%\BiliPai` = `False`，全部配置、日志、弹幕/字幕缓存均落盘于便携包同级 `data/` 目录。

#### Phase 4 Step 4.3 桌面端视觉还原、液态玻璃、标题栏与设置全页修复（`[Verified]`）
- **首屏数据与 Wbi 预热修复**：在 `desktopMain/.../Main.kt` 接入 `ContentFilterRules.prepareProcessCollector()`、`ContentFilterRules.collect(...)` 与后台 `WbiKeyManager.prewarmStorage(...)`，消除 `ContentFilterRules.current == null` 造成的推荐流长期停留在骨架屏问题。
- **Win10 默认浅色主题与 OpenGL 渲染后端**：`Win10Compatibility.probeWindowsAppsUseLightTheme()` 读取 `HKCU\...\Themes\Personalize\AppsUseLightTheme` 与 `resolveThemePreferenceState` 联动（默认遵循 Windows 浅色白色背景）；`desktopApp/build.gradle.kts` 与 `Win10Compatibility` 默认 `-Dskiko.renderApi=OPENGL`（经实机 GT 640M 探测避免 DX12 适配失败回退卡顿）。
- **Android 1:1 液态玻璃、动效与左侧导航栏**：`PlatformUiSupport.desktop.kt` 将 `platformSdkInt()` 对齐为 `33`，并在 `Main.kt` / `DesktopShellScreen.kt` 完整接入 `SettingsManager.getAppThemeConfig`（真实 `liquidGlassEnabled` / `uiEntranceAnimationEnabled`）、`ThemeSwitchSnapshotHost`、`ProvideUnifiedBlurIntensity`、`LocalLiquidGlassRenderConfig`、`LocalMainHazeState` + `Modifier.hazeSourceCompat`、以及 Android 原生 `FrostedSideBar`（默认显示 `推荐 / 动态 / 历史 / 听视频 / 我的` 5 项一级导航，替代原 10 项黑色 Material Rail）。
- **极简标题栏与全设置页通行**：`Win10TitleBar.kt` 精简为左侧纯 `BiliPai` 标志+标题与右侧 3 个标准窗口按钮（最小化 / 最大化 / 关闭）；`DesktopRouteHost.kt` 对 `SettingsScreen` / `SettingsCategoryScreen` 补全 `forceSinglePaneContent = true`、共享 `SettingsViewModel` 与 `mainHazeState`。新增 `DesktopScreenRenderVerificationTest`（`desktopTest` `32/32` 全绿），使用 `ImageComposeScene` 对首页、动态、历史、听视频、个人中心及全部 30 个设置/分类/插件/隐私/备份子页完成浅色渲染（亮度 > 0.55）与非空节点实测校验。

#### Phase 4 Step 4.4 `/swarm` 并行专项修复与停机存案（`[In Progress]` — 2026-12-06 10:56 暂停交接）
> **状态说明**：本阶段代码修改已全部落地本地仓库并暂停，尚有最新合流构建、`:shared-feature`/`:desktopApp` 全量单测、MSI/便携包重打及真机 GUI 验收待下一棒完成；详见根目录 [SWARM_HANDOFF_ARCHIVE.md](SWARM_HANDOFF_ARCHIVE.md)。
- **液态玻璃文字不遮挡与诊断开关接线**：新增 `platformSupportsOffscreenBackdropCapture()`（Desktop 返回 `false`），修复 `FloatingBottomBar.kt`、`TopBar.kt`、`VerticalPhoneDock.kt` 在 Skiko 离屏拦截模式下选中文案变空白/被遮挡问题；`SettingsScreenPlatformSupport.desktop.kt` 接线增强诊断日志开关。
- **Win10 原生无边框 Aero 吸附与拖拽缩放**：`Win10NativeWindowSupport.kt` 实现 `installBorderlessAeroSnap(window)`（注入 `WS_THICKFRAME | WS_CAPTION | WS_MAXIMIZEBOX | WS_MINIMIZEBOX`、JNA `GWLP_WNDPROC` 处理 `WM_NCCALCSIZE`/`WM_NCHITTEST`/`WM_GETMINMAXINFO` 与 1px `DwmExtendFrameIntoClientArea`），清理 `Win10TitleBar.kt` 竞争 `detectDragGestures` 并在 `Main.kt` 启动挂载；`Win10DwmCompatibilityTest.kt` 补充边缘吸附/热区测试。
- **图片封面加载与启动速度优化**：`DesktopCoilConfig.kt` 接入 `BiliImageQualityInterceptor()` 与共享 `NetworkModule.okHttpClient` 的 `OkHttpNetworkFetcherFactory`（并发 `32/16`、`CachePolicy.ENABLED` 与失败日志监听）；`DesktopRuntimeBootstrap.kt` 补充 `NetworkModule.prewarmHomeHosts()` 异步预解析 DNS。
- **桌面端全设置项、动效与播放器联动**：
  - `SettingsManager.kt` 新增 `KEY_DESKTOP_VISUAL_DEFAULTS_V2` 默认开启桌面侧栏模式；`DesktopAdaptiveLayoutPolicy.kt` 与 `DesktopShellScreen.kt` 完整联动左/右侧栏、底部浮栏/贴底栏、`bottomBarLabelMode` 与液态玻璃/模糊模式；`DesktopRouteHost.kt` 对非播放器路由启用受控 `AnimatedContent` 过渡；`Main.kt` 接入 `buildDisplayMetricsSnapshot` + `withDensityScale` 实现全局 UI 缩放/DPI 覆盖。
  - `BiliPlayerEngine.kt`、`MpvPlayerEngine.kt`、`DesktopPlayerSessionController.kt` 联动硬件解码开关（`hwdec`）、默认倍速、完整弹幕样式/屏蔽设置及 `Anime4KPlugin` 预设，并使用真实 `AppRuntimeContext` 初始化 `PlaybackProgressManager`。
- **主题装扮扩展与 0 FPS 桌面氛围感**：新增 `ThemeAtmosphereBackdrop.kt`，打通 Win10 DWM 主题色/壁纸取色（`SystemWallpaperSeed.desktop.kt`、`SeedWallpaperColorScheme.desktop.kt`、`WallpaperColorCompatibility.kt/.desktop.kt`），修复 `.json` 皮肤资源回退与 `.mp4` 防误入 Coil（`UiSkinComposition.desktop.kt`、`ProfilePlatformSupport.desktop.kt`），并将氛围背景与皮肤插槽扩展至首页、动态、我的、设置、分类、分区、空间与播放器伴随侧栏，且补充 `.bpskin` 导入/切换与 `SkinCatalogScreen` 交互。
- **登录后首页推荐与动态页加载修复**：修复 `TokenManager.kt` DataStore/DPAPI 状态恢复与会话失效清理、`WbiKeyManager.kt` 票据与缓存失效、`BuvidManager.kt` Web 风控 Cookie 激活（`buvid3`/`buvid4`）、`SessionRepository.kt` 凭据保存、`VideoRepository.kt` 单源 `WEB` 降级回退至 `MOBILE`/`DESKTOP`/`guestApi`、`HomeViewModel.kt` 账号切换后空流骨架屏死锁，以及 `DynamicRepository.kt` / `DynamicFeedPageDataSource.kt` / `DynamicViewModel.kt` 的风控重试与 `DynamicPersonalFeedApi` gRPC 回退。
- **当前验证进度记录**：已完成合流修复，并进入 Step 4.5 `v0.11.8` 发布验收。

#### Phase 4 Step 4.5 `v0.11.8 (642)` 合流收敛、Windows 原生更新通道与首轮正式打包发布（`[Verified]` — 2026-12-19）
- **跨模块可见性与单测收敛**：修复 Step 4.4 合流遗留的 `HomeWallpaperSelection`、`BuiltinPluginIds`、`localFileImageModel`、`DesktopRouteHost` `layoutSpec` 传递及 `SystemWallpaperSeed.desktop.kt` 加权采样四舍五入精度问题；`:shared-feature:desktopTest`（8 套件全绿）与 `:desktopApp:desktopTest`（10 套件含 35+ 路页面 `ImageComposeScene` 浅色渲染与 `libmpv-2.dll` 冒烟校验）100% 通过。
- **Windows 桌面端版本、应用图标与在线更新通道补齐**：
  - `DesktopRuntimeBootstrap` 注入 `isDesktopRuntime = true`、`versionName = "0.11.8"`、`versionCode = 642` 与 `githubRepoSlug = "myqf789/BiliPai-Windows"`，修复桌面端设置页仍显示 `0.10.6 (624)` 及在线更新误查上游 Android `.apk` 的问题。
  - `AppUpdateModels` / `AppUpdateAssetSelectionPolicy` / `AppUpdateChecker` / `AppUpdateMirrorPolicy` 新增桌面端 `.msi` / 便携 `.zip` 识别与镜像加速校验支持，不影响 Android 端原有 `.apk` 更新逻辑。
  - 生成并挂载多尺寸高清 Windows 应用图标 `desktopApp/icons/bilipai.ico`（16/32/48/256 px）与窗口图标 `bilipai-icon.png`，替代 Compose Desktop 默认占位图标。
- **`v0.11.8` 双产物打包与独立可执行文件实测**：
  - `BiliPai-0.11.8.msi`：`249,897,934` bytes（SHA-256 `7fb1ecbd388f3c71f428f28f835bbb35b5246da38e0c8df607f6db9cf9b7b83b`）
  - `BiliPai-Win10-x64-portable.zip`：`248,549,113` bytes（SHA-256 `dc4b1d46f310e457d549e98a77a3cd5423a1862b22a41751b1d6ca5bef71aefa`）
  - 独立打包产物 `BiliPai.exe --smoke-player` 实测：`mpvApi=131079`、`shaders=7`、`danmaku=2/2`、`subtitles=1`、`listenMode=no/null->1`、`processRSS=194.39 MiB`、`jvmHeapUsed=16.79 MiB`。

#### Phase 4 Step 4.6 `v0.11.9 (643)` 首页/动态/历史记录加载修复与全屏/切画质卡顿优化（`[Verified]` — 2026-12-20）
- **首页与动态无法加载根因修复（Issue #1）**：
  - `ContentFilterRules.kt` 新增 `seedDefaultIfUnset()`；`DesktopRuntimeBootstrap.kt` 启动期先 `awaitRestore(2_000L)` 等待 `TokenManager` 会话恢复，再预置默认 `ContentFilterSnapshot()` 并将 `ContentFilterRules.collect(...)` 拆入独立协程（加 `onStart`/`catch` 回退，不再阻塞在 `JsonPluginManager.initialize` 之后），消除 `HomeViewModel.uiState` 与 `DynamicViewModel.uiState` 在 `filterNotNull()` 上永久卡死的问题。
- **桌面端历史记录无限骨架屏修复**：
  - `DesktopRouteHost.kt` 进入 `BiliPaiNavKey.History` / `HistorySearch` 时补调 `LaunchedEffect(historyViewModel) { historyViewModel.enterBrowsingSession() }`（与 Android `AppNavigation` 对齐），并在 `DesktopVersionAndUpdatePolicyTest` 新增回归测试验证会话激活与幂等性。
- **全屏退出与切换画质卡顿修复（Issue #1）**：
  - `DesktopRouteHost.kt` 与 `DesktopShellScreen.kt` 将 `DesktopPlayerHostScreen` 收敛到单一持久化 Compose 调用点，避免全屏/双栏/单栏切换卸载重建 `Win32MpvVideoCanvas`（不再触发 `wid=0` 销毁重建 D3D11 交换链）。
  - `Main.kt` 记住全屏前的窗口态（`lastWindowedPlacement`），退出全屏时恢复原最大化/浮动状态。
  - `MpvPlayerEngine.kt` 将 Swing/Compose EDT 线程发起的 `libmpv` 命令异步卸载至专用单线程执行器（`BiliPai-mpv-cmd-*`），改为 `change-list audio-files set` 单次并加载 DASH 音视频轨，去重 `attachWindowHandle` 并增加 `desiredVideoEnabled` 守卫防止初始 `vid="auto"` 竞态覆盖听视频态；`DesktopPlayerSessionController.kt` 对重复点击当前画质/音轨/CDN 做幂等跳过；`DesktopTrayController.kt` 改用打包图标 `bilipai-icon.png`。
- **测试与双产物实测**：
  - `:core-data:desktopTest`（65 suites / 339 tests）、`:core-player:desktopTest`（6 suites / 15 tests）、`:shared-feature:desktopTest`（8 suites / 22 tests）、`:desktopApp:desktopTest`（10 suites / 41 tests）全部 0 失败通过。
  - `BiliPai-0.11.9.msi`：`249,914,316` bytes（SHA-256 `2ba466b1b0edffdf00b4200b5b1b689bbfe5f4307b7eecb1213adc8411d93e37`）
  - `BiliPai-Win10-x64-portable.zip`：`248,563,464` bytes（SHA-256 `bc2d99496ded26102f7a8aac39f57ecb18da469607b34382ac42407f48261dd8`）
  - 独立打包产物 `BiliPai.exe --smoke-player` 实测：`mpvApi=131079`、`shaders=7`、`danmaku=2/2`、`hitTest=OK`、`subtitles=1`、`listenMode=no/null->1`、`processRSS=187.63 MiB`、`jvmHeapUsed=18.84 MiB`、`processCpuTimeMs=5656`。
