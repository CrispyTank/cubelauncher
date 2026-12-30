# CubeLauncher · 积木启动器 1.4.0

一个**桌面 + 手机双端**的 Minecraft 启动器：全量版本清单、多镜像下载、Fabric 安装、Modrinth 模组下载与详情页（图标 / 画廊 / 指定版本 / 微软翻译汉化）、一键启动。

- 桌面端：Java 17+，Swing 界面，Windows / Linux / macOS 通用（同一份 jar）
- 手机端：Android 4.4+（minSdk 21 / targetSdk 34），APK 直接安装；**JVM 与图形层都是自研内置**
- 零第三方运行时依赖：JSON、HTTP、下载器、SHA-1 校验、安装、启动、Markdown 渲染、翻译客户端全部手写

## 下载（免编译）

到 [Releases](../../releases) 取 1.4.0 的构建产物：

| 文件 | 平台 | 说明 |
| --- | --- | --- |
| `CubeLauncher-1.4.0-windows-x64-portable.zip` | Windows x64 | 解压即用，自带 Java 17 运行时 |
| `CubeLauncher.exe` | Windows x64 | 单文件 exe，需要系统 Java 17+ |
| `CubeLauncher-1.4.0-linux-x64.run` | Linux x64 | 单文件自解压包，自带运行时 |
| `CubeLauncher-1.4.0-android.apk` | Android 4.4+ | 手机版（debug 签名） |
| `CubeLauncher.jar` / `CubeLauncherCLI.jar` | 全平台 | 图形界面 / 命令行（需 Java 17） |

## 1.4.0 · 手机端图形层（第 2 块）：GL4ES + 自写 GLFW/EGL 桩 + 自写 LWJGL3

四个组件全部内置进 APK，三个 ABI（arm64-v8a / armeabi-v7a / x86_64）各带四个 `.so`：

| 组件 | 来源 | 规模 |
| --- | --- | --- |
| `libgl4es.so` | 上游 GL4ES（**MIT**，vendored，commit `afa2a34`，源码零改动） | 导出 1223 个 `gl*` 符号，47 个必经函数逐个校验 PASS |
| `libcubeglfw.so` | 自写纯 C：窗口 / EGL 上下文 / Swap / GL 符号解析 / 输入事件队列 | 26 个 `cube_window_*` 导出符号 |
| `libcubelwjgl.so` | 自写纯 C：LWJGL3 的 JNI 胶水 | 122 个 `Java_org_lwjgl_*` 符号，与 Java native 方法双向零缺失 |
| `org.lwjgl.*` 兼容层 | 自写纯 Java：GLFW / GL11 / GL20 / GL30 / MemoryUtil 等 | 35 类 436 方法（389 个公开方法） |

- 手机上看真东西：设置页 →「图形层自检（EGL/GLES pbuffer）」/「图形层演示（把三角形画到本机屏幕）」。后者把 `SurfaceView` 的 `Surface` 经 `ANativeWindow_fromSurface` 交给平台层建 EGL 窗口，在进程内 JVM 里逐帧清屏 + 着色器三角形 + 每秒 FPS。
- 本机 host 实测通过（真 JDK17 + Mesa EGL/GLES 3.2 + xvfb-run）：清屏取色、GLSL 编译链接、VBO+VAO 三角形、`glReadPixels` 像素判定、GL4ES 立即模式通路全部 PASS；窗口桩 26 项冒烟 ALL PASS。
- **没有一行 GPL 代码**：PojavLauncher / PojavLib 的源码与二进制都不参与构建，也不随包分发。
- **还没做**：让 Minecraft 本身在手机上渲染还差第 3 块（LWJGL 符号补齐、OpenAL/STBImage 后端、手机端 classpath 剔除官方 `lwjgl-*.jar` 换 `lwjgl-cube.jar` 的启动接线）。所以「启动游戏」仍只生成启动命令，不假装启动成功。详见 [`docs/手机运行层.md`](docs/手机运行层.md) 与 [`docs/lwjgl-surface.md`](docs/lwjgl-surface.md)。

## 1.3.0 · 手机端自研运行层第 1 块：原生 JVM

- 新增 `libcubejvm.so`（arm64-v8a / armeabi-v7a / x86_64）：预加载 `runtime/jre17/lib/*.so` 与 `lib/server/*.so`，`dlopen libjvm.so`，再用 `JNI_CreateJavaVM` 在应用进程里建虚拟机。
- 建好后立刻在新 JVM 里读 `java.version / os.arch / java.vm.name`，能返回才算起来；界面入口在设置页「Java 运行时自检（原生 JVM）」。
- JNI 符号与 `javap -s` 描述符已核对一致；APK 内已带三个 ABI 的 `.so`。

## 1.2.0 · WE Loader 集成、手机版横屏与 FCL 式布局

- **WE Loader**（同组织 CrispyTank/we_loader 的自研模组加载器）：版本页「安装 WE Loader」下载官方 `WE-Loader-2.5.0-dist.zip`，只解压 `versions/` 与 `libraries/`，核对 jar SHA-1 后生成派生版本 `WE-Loader-2.5.0`（`inheritsFrom=1.20.1`），启动命令带 `-javaagent` 指向 `mods/`；命令行 `Cli we` / `Cli we list`。
- **手机版横屏三栏**：左侧竖排导航、中间版本列表、右侧详情与操作，底部状态条与日志。
- **手机版 Java 运行时自动下载**：按设备 ABI 从 PojavLauncher 的 android-openjdk-build-multiarch 下载 JRE 17 到 `<游戏目录>/runtime/jre17/`，运行期下载、不随 APK 分发（GPLv2 + Classpath Exception，归属见 `docs/THIRD_PARTY_NOTICES.md`）。

## 1.1.1 修复

上一版手机端日志显示「已加载 936 个版本」但界面空白：`weight()` 只有「宽度 0 + weight」的横向语义，却被用在纵向容器上，控件宽度被算成 0。1.1.1 新增 `weightV()` 并改正四处调用点。

## 功能

- **全量版本清单**：`version_manifest_v2.json`，936 个版本（正式版 / 快照 / 远古），可导出 CSV。
- **多下载源**：官方、BMCLAPI、HKMC 主线路 / EO、Ferris（Cloudflare R2）、FastMirror、CERNET；每个文件「镜像优先 → SHA-1 校验 → 失败回落官方」，同源连续失败 5 次冷却 3 分钟。
- **完整安装**：客户端 jar、全部库（含 rules）、原生库、资源索引、3600+ 资源对象、日志配置。
- **Fabric**：从 Fabric Meta 拉加载器列表，生成派生版本，复用同一安装流水线。
- **模组**：Modrinth 搜索（关键词 / 游戏版本 / 加载器），列表带真实图标；详情页三个页签——简介（可汉化）、图片（图标 + 画廊）、版本（全量版本，指定版本下载，更新日志同屏）。
- **汉化**：微软翻译 Azure Translator v3（自备 Key），Markdown 结构保留，译文按「通道 + 语言 + 原文」落盘缓存。
- **启动**：Java 探测与版本匹配、离线登录（UUID 稳定）、JVM/游戏参数按 rules 生成、日志落盘。

## 截图

| 版本列表 | 模组列表（带图标） |
| --- | --- |
| ![](docs/images/ui-version.png) | ![](docs/images/ui-mod.png) |

| 模组详情 | 图片页 | 指定版本 |
| --- | --- | --- |
| ![](docs/images/ui-mod-detail.png) | ![](docs/images/ui-mod-images.png) | ![](docs/images/ui-mod-versions.png) |

## 构建

```bash
# 一键（桌面 jar + 图形层 Java 包 + gradle assembleDebug + 图形层校验）
scripts/build.sh all

# 或者分开
scripts/build.sh desktop     # CubeLauncher.jar / CubeLauncherCLI.jar
scripts/build.sh android     # lwjgl-shim/gfx-demo jar + gradle assembleDebug
scripts/build.sh gfx-check   # GL4ES 符号 / 窗口桩 host 冒烟 / LWJGL host 端到端

# 发布打包（Windows exe、Linux 自带运行时单文件、APK、源码包、SHA256SUMS）
scripts/pack-release.sh 1.4.0
```

环境：JDK 17（`/home/user/jdk/jdk-17.0.21.1+2`）、Android SDK 34 + NDK 27（`ndkVersion '27.0.12077973'`）、Gradle 8.7。host 图形层测试需要 Mesa EGL/GLES2 与 `xvfb-run`。

## 目录

```
core/          纯 Java 引擎（桌面 + Android 共用）：清单 / 镜像 / 下载 / 安装 / 启动 / Modrinth / 翻译 / Markdown
desktop/       Swing 界面（MainFrame / ModDetailDialog）
android/       Android 工程（Activity + ModDetailSheet + GfxDemoActivity）
  app/src/main/cpp/   cubejvm.c（进程内 JVM）/ GL4ES（vendored）/ cubeglfw（窗口桩）/ cubelwjgl（JNI 胶水）
lwjgl-shim/    自写 org.lwjgl.* 兼容层（Java），编成 assets/lwjgl-cube.jar
gfx-demo/      图形层演示程序（编成 assets/gfxdemo.jar）
scripts/       build.sh / pack-release.sh / gen-lwjgl-surface.sh
tools/         命令行（Cli）
docs/          完整说明、手机运行层、LWJGL 覆盖范围、安全评估、第三方声明、截图
```

完整文档见 [`docs/README.md`](docs/README.md)。

## 许可

自有代码与自写图形层采用 MIT，见 [`LICENSE`](LICENSE)。第三方：GL4ES（MIT，全文见 `docs/LICENSES/GL4ES-MIT.txt`）随包 vendored；运行时下载的 JRE 与模组版权归原权利人。完整归属见 [`docs/THIRD_PARTY_NOTICES.md`](docs/THIRD_PARTY_NOTICES.md)，安全说明见 [`docs/安全评估.md`](docs/安全评估.md)。本项目不分发任何 Minecraft 游戏文件。
