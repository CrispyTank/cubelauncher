# CubeLauncher · 积木启动器 1.1.1

一个**桌面 + 手机双端**的 Minecraft 启动器：全量版本清单、多镜像下载、Fabric 安装、Modrinth 模组下载与详情页（图标 / 画廊 / 指定版本 / 微软翻译汉化）、一键启动。

- 桌面端：Java 17+，Swing 界面，Windows / Linux / macOS 通用（同一份 jar）
- 手机端：Android 4.4+（minSdk 21 / targetSdk 34），APK 直接安装
- 零第三方运行时依赖：JSON、HTTP、下载器、SHA-1 校验、安装、启动、Markdown 渲染、翻译客户端全部手写

## 下载（免编译）

到 [Releases](../../releases) 取 1.1.1 的构建产物：

| 文件 | 平台 | 说明 |
| --- | --- | --- |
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
