# CubeLauncher · 积木启动器 1.3.0

一个**桌面 + 手机双端**的 Minecraft 启动器：全量版本清单、多镜像下载、Fabric 安装、Modrinth 模组下载与详情页（图标 / 画廊 / 指定版本 / 微软翻译汉化）、一键启动。

- 桌面端：Java 17+，Swing 界面，Windows / Linux / macOS 通用（同一份 jar）
- 手机端：Android 4.4+（minSdk 21 / targetSdk 34），APK 直接安装
- 零第三方运行时依赖：JSON、HTTP、下载器、SHA-1 校验、安装、启动、Markdown 渲染、翻译客户端全部手写

## 下载（免编译）

到 [Releases](../../releases) 取 1.1.1 的构建产物：

| 文件 | 平台 | 说明 |
| ---
## 1.3.0 · 手机端自研运行层第 1 块：原生 JVM

- 新增 `libcubejvm.so`（arm64-v8a / armeabi-v7a / x86_64）：预加载 `runtime/jre17/lib/*.so` 与 `lib/server/*.so`，`dlopen libjvm.so`，再用 `JNI_CreateJavaVM` 在应用进程里建虚拟机。
- 建好后立刻在新 JVM 里读 `java.version / os.arch / java.vm.name`，能返回才算起来；界面入口在设置页「Java 运行时自检（原生 JVM）」，失败会指出卡在哪一步。
- JNI 符号与 `javap -s` 描述符已核对一致；APK 内已带三个 ABI 的 `.so`。
- **还没做**：图形层（LWJGL3 → GLES / GLFW 窗口 / 输入音频）。所以「启动游戏」目前是「检查 Java → 生成启动命令 → 提示缺图形层」，不假装成功。分层与下一步写在 `docs/手机运行层.md`。


## 1.2.0 · WE Loader 集成、手机版横屏与 FCL 式布局

**WE Loader（同组织 CrispyTank/we_loader 的自研模组加载器）**

- 版本页新增「安装 WE Loader」：下载官方 `WE-Loader-2.5.0-dist.zip`（约 3.2 MB），只解压其中的 `versions/` 与 `libraries/`，其余（LICENSE / wiki / 示例源码）忽略。
- 解压后按分发包里的版本清单核对加载器 jar 的 SHA-1（`7f629ceb…49e03`），不一致直接报错，不带病启动。
- 派生版本 `WE-Loader-2.5.0`（`inheritsFrom=1.20.1`）会自动补齐 1.20.1 的库与资源，然后出现在版本列表最上面，选中即可启动；启动命令里带 `-javaagent:libraries/io/weloader/we-loader/2.5.0/we-loader-2.5.0.jar=…/mods`（Java Agent 形态注入），并支持 HMCL 风格的 `${libraries_directory}` / `${pure_directory}` 占位符。
- 已实测：`plan WE-Loader-2.5.0` 生成的命令行包含该 jar、`-javaagent` 指向 `mods/`、主类为 `net.minecraft.client.main.Main`、classpath 里有 `versions/1.20.1/1.20.1.jar`。
- 命令行：`Cli we`（安装）、`Cli we list`（查看已装版本与随包示例模组）。
- 兼容处理：版本清单里「有 path / sha1 但没有 url」的库按**本地库**处理，缺文件时报「缺少本地库」而不是去 libraries.minecraft.net 撞 404。

**手机版：横屏 + FCL 式三栏**

- 锁定横屏（`sensorLandscape`），左侧竖排导航（版本 / 模组 / 设置），中间版本列表，右侧版本详情与操作按钮，底部状态条与日志——和 FCL 桌面式的分区一致，不再是一列竖着滚。
- 底部按钮改为「启动游戏 / 安装 WE Loader」，与原「下载并安装 / 导出参数 / 安装 Fabric」分成两排。

**手机版：Java 运行时自动下载**

- 设置页与启动流程里新增「下载 / 检查 Java 17 运行时」，按设备 ABI（arm64-v8a / armeabi-v7a / x86_64 / x86）自动选包，从 PojavLauncher 的 android-openjdk-build-multiarch 下载，解压到 `<游戏目录>/runtime/jre17/`，并给 `bin/*` 与 `*.so` 设置可执行位。
- 解压用 commons-compress + xz，带路径穿越校验；已在本机用真实的 `jre17-arm64-20220817-release.tar.xz` 验证：252 个文件、`bin/java` 存在且可执行。
- 运行时是运行期下载，不随 APK 分发（GPLv2 + Classpath Exception），归属见 `THIRD_PARTY_NOTICES.md`。

**手机版还没做到的（说清楚，不糊弄）**

- 真正把游戏画面渲染到手机上，需要 LWJGL 替换层 + GL4ES/VirGL + PojavLib 一类原生库（PojavLauncher / FCL 的核心工作量）。本 APK 目前**不带**这些 .so，所以「启动游戏」会先检查 Java，再生成可直接执行的启动命令并提示这一点；版本文件、库、资源、mods 都已按标准 `.minecraft` 结构准备好，接上图形层即可运行。
- 这是下一步的主线，不是一句「已支持手机启动」能糊过去的。

 | --- | --- |
| `CubeLauncher-1.1.1-windows-x64-portable.zip` | Windows x64 | 解压即用，自带 Java 17 运行时 |
| `CubeLauncher.exe` | Windows x64 | 单文件 exe，需要系统 Java 17+ |
| `CubeLauncher-1.1.1-linux-x64.run` | Linux x64 | 单文件自解压包，自带运行时 |
| `CubeLauncher-1.1.1-android.apk` | Android 4.4+ | 手机版（debug 签名） |
| `CubeLauncher.jar` / `CubeLauncherCLI.jar` | 全平台 | 图形界面 / 命令行（需 Java 17） |

## 功能

- **全量版本清单**：`version_manifest_v2.json`，936 个版本（正式版 / 快照 / 远古），可导出 CSV。
- **多下载源**：官方、BMCLAPI、HKMC 主线路 / EO、Ferris（Cloudflare R2）、FastMirror、CERNET；每个文件「镜像优先 → SHA-1 校验 → 失败回落官方」，同源连续失败 5 次冷却 3 分钟。
- **完整安装**：客户端 jar、全部库（含 rules）、原生库、资源索引、3600+ 资源对象、日志配置。
- **Fabric**：从 Fabric Meta 拉加载器列表，生成派生版本，复用同一安装流水线。
- **模组**：Modrinth 搜索（关键词 / 游戏版本 / 加载器），列表带真实图标；详情页三个页签——简介（可汉化）、图片（图标 + 画廊，点击看大图）、版本（全量版本，筛选后下载**指定版本**，更新日志同屏）。
- **汉化**：微软翻译 Azure Translator v3（自备 Key），Markdown 结构保留（段落合并、列表前缀、代码块原样、表格逐格），译文按「通道 + 语言 + 原文」落盘缓存。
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
# 桌面端（无需 Maven/Gradle）
JAVA_HOME=/path/to/jdk17
$JAVA_HOME/bin/javac -encoding UTF-8 --release 17 -d build/classes \
  $(find core/src/main/java desktop/src/main/java -name "*.java")
$JAVA_HOME/bin/jar --create --file CubeLauncher.jar \
  --main-class com.cubelauncher.desktop.Main -C build/classes .

# 手机端（Android SDK 34 + Gradle 8.7）
cd android
echo "sdk.dir=/path/to/android-sdk" > local.properties
gradle assembleDebug
```

## 目录

```
core/      纯 Java 引擎（桌面 + Android 共用）：清单 / 镜像 / 下载 / 安装 / 启动 / Modrinth / 翻译 / Markdown
desktop/   Swing 界面（MainFrame / ModDetailDialog）
android/   Android 工程（单 Activity + ModDetailSheet）
tools/     命令行（Cli）
docs/      完整说明（README.md）、安全评估、第三方声明、截图
```

完整文档见 [`docs/README.md`](docs/README.md)。

## 1.1.1 修复

上一版手机端日志显示「已加载 936 个版本」但界面空白：`weight()` 辅助方法只有「宽度 0 + weight」的横向语义，却被用在纵向容器（内容区、版本列表、模组列表、设置页滚动区）上，控件宽度被算成 0。1.1.1 新增 `weightV()`（宽度 MATCH_PARENT、高度 0 + weight）并改正四处调用点。

## 许可

代码采用 MIT，见 `LICENSE`。第三方服务与游戏内容归属见 `docs/THIRD_PARTY_NOTICES.md`，安全说明见 `docs/安全评估.md`。本项目不分发任何 Minecraft 游戏文件。
