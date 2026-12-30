# CubeLauncher · 积木启动器 1.4.0

一个**桌面 + 手机双端**的 Minecraft 启动器：全量版本清单、多镜像下载、Fabric 安装、Modrinth 模组下载与详情页（图片 / 指定版本 / 微软翻译汉化）、一键启动。

- 桌面端：Java 17+，Swing 界面，Windows / Linux / macOS 通用（同一份 jar）
- 手机端：Android 4.4+（minSdk 21 / targetSdk 34），APK 直接安装
- 零第三方运行时依赖：JSON、HTTP、下载器、校验、安装、启动、Markdown 渲染、翻译客户端全部手写，只有一个 jar / 一个 APK

![版本与下载](images/ui-version.png)

---
## 1.4.0 · 手机端自研运行层第 2 块：图形层（GL4ES + 自写 GLFW/EGL 桩 + 自写 LWJGL3）

四个组件全部内置进 APK，三个 ABI（arm64-v8a / armeabi-v7a / x86_64）各带四个 `.so`：

| 组件 | 来源 | 规模 |
| --- | --- | --- |
| `libgl4es.so` | 上游 GL4ES（MIT，vendored，commit `afa2a34`，未改源码） | 导出 1223 个 `gl*` 符号，47 个必经函数逐个校验 PASS |
| `libcubeglfw.so` | 自写纯 C：窗口 / EGL 上下文 / Swap / GL 符号解析 / 输入事件队列 | 26 个 `cube_window_*` 导出符号 |
| `libcubelwjgl.so` | 自写纯 C：LWJGL3 的 JNI 胶水 | 122 个 `Java_org_lwjgl_*` 符号，与 Java native 方法双向零缺失 |
| `org.lwjgl.*` 兼容层 | 自写纯 Java：GLFW / GL11 / GL20 / GL30 / MemoryUtil 等 | 35 类 436 方法（389 个公开方法），逐类清单见 `docs/lwjgl-surface.md` |

- **手机上看真东西**：设置页新增「图形层自检（EGL/GLES pbuffer）」与「图形层演示（把三角形画到本机屏幕）」。后者把 `SurfaceView` 的 `Surface` 经 `ANativeWindow_fromSurface` 交给平台层建 EGL 窗口，进程内 JVM 里逐帧清屏 + 着色器三角形 + 每秒 FPS。
- **本机 host 实测通过**：真 JDK17 + Mesa EGL/GLES 3.2 + xvfb-run，清屏取色、GLSL 编译链接、VBO+VAO 三角形、`glReadPixels` 像素判定、GL4ES 立即模式通路全部 PASS；窗口桩的 26 项冒烟（事件队列 / 按键状态 / 剪贴板 / `get_proc`）也是 ALL PASS。
- **一行 GPL 代码都没有**：PojavLauncher / PojavLib 的源码与二进制都不参与；GL4ES 是 MIT，其余三层是本仓库自写。
- **还没做（说清楚）**：让**Minecraft 本身**在手机上渲染还差第 3 块——LWJGL 符号补齐（monitor/vidmode/GL33/MemoryStack/输入回调）、OpenAL 与 STBImage 后端、手机端 classpath 剔除官方 `lwjgl-*.jar` 换成 `lwjgl-cube.jar` 的启动接线。所以「启动游戏」仍只生成启动命令，不假装启动成功。分层、缺口与实测输出见 `docs/手机运行层.md`。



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



## 1. 功能清单

| 模块 | 能力 |
| --- | --- |
| 全量版本清单 | 读取 `version_manifest_v2.json`（兼容旧版 `version_manifest.json`），展示 **936 个版本**（正式版 / 快照 / 远古 Beta / 远古 Alpha），含版本名、类型、发布时间、详情链接、SHA-1、合规等级，可一键导出 CSV |
| 多下载源 | 官方源 + BMCLAPI + HKMC 主线路 + HKMC EO + Ferris（R2）+ FastMirror + CERNET，另支持自定义根地址 |
| 下载可靠性 | 每个文件「镜像优先 → SHA-1 校验 → 失败自动回落官方」；同一源连续失败 5 次自动冷却 3 分钟，避免上千个资源对象逐个撞墙 |
| 完整安装 | 客户端 jar、全部库（含 rules 判定）、原生库解压、资源索引、3600+ 资源对象、日志配置、旧版 virtual / map_to_resources 资源映射 |
| 启动 | Java 运行时探测与版本匹配、离线登录（UUID 稳定）、JVM/游戏参数按 rules 生成、进程启动与日志落盘 |
| Fabric | 从 Fabric Meta 拉加载器列表（实测 255 个），生成派生版本 JSON，复用同一安装流水线 |
| 模组下载 | Modrinth 公开 API：按关键词 + 游戏版本 + 加载器（fabric/forge/neoforge/quilt）搜索，**列表直接显示模组图标**，一键装最新兼容版本 |
| 模组详情（1.1.0 新增） | 详情窗口三个页签：**简介**（可一键汉化 / 看原文）、**图片**（图标 + 画廊截图，点击看大图）、**版本**（308 个版本全量列出，按游戏版本 / 加载器 / 类型筛选，**选中任意一版只下载这一版**，更新日志同屏） |
| 汉化（1.1.0 新增） | 微软翻译 Azure Translator v3 通道，Markdown 结构保留（标题、列表、引用、表格、代码块），译文按「原文 + 目标语言」落盘缓存；未填 Key 时给出明确提示并引导到设置页 |
| 手机版 | 清单浏览、下载安装、Fabric 安装、模组搜索 + 详情弹窗（图片 / 汉化 / 指定版本下载）、启动参数导出（`.sh` / `.json`） |
| 命令行 | `CubeLauncherCLI.jar`：`mirrors / list / meta / install / plan / launch / java / fabric / mods / project / modversions / translate / installmod` |

模组页（每行带 Modrinth 真实图标，搜索 `sodium` 在 1.20.1 / fabric 下命中 24 条）：

![模组下载](images/ui-mod.png)

详情窗口总览（图标、下载量/关注/许可、简介原文、图片 7 张、版本 308 个）：

![模组详情](images/ui-mod-detail.png)

---

## 1.1 模组图片、指定版本与汉化

### 图片

- 列表与详情页的图标、画廊图都来自 Modrinth CDN。
- Modrinth 只提供 `.webp`（实测 `.png`、`?format=png` 均 404），而 Java 自带 ImageIO 解不了 WebP。程序先按原图解码，失败自动经 `wsrv.nl` / `images.weserv.nl` 转成 PNG 再解码，并缓存到 `<游戏目录>/../.cubelauncher/cache/img`，第二次打开秒开。
- 画廊用 `raw_url`（原图）而不是 350px 缩略图，点开大图按 1600px 重新拉取，画面清晰。

图片页（图标 + 6 张对比截图）：

![模组图片](images/ui-mod-images.png)

点击任意一张进入大图（Esc 或再点一下关闭）：

![大图预览](images/ui-mod-preview.png)

### 指定版本下载

「版本」页把该项目**全部 308 个版本**列出（版本号 / 类型 / 游戏版本 / 加载器 / 发布时间 / 下载量）。顶部三个筛选框：游戏版本可**直接输入**（如 `1.20.1`，支持 `1.20` 前缀匹配）、加载器、类型。选中一行 → 更新日志与文件名即时显示 → 点「下载 mc1.20.1-0.5.13-fabric」只下这一个版本，落盘到 `mods/`。

筛选 `1.20.1` 后剩 13 条，首行为 `mc1.20.1-0.5.13-fabric`：

![版本筛选](images/ui-mod-versions.png)

下载完成（状态栏 `已下载 sodium-fabric-0.5.13+mc1.20.1.jar → mods/`，文件 971 KB、750 个条目、含 `fabric.mod.json`）：

![指定版本下载](images/ui-mod-download.png)

### 汉化（微软翻译）

- 通道：Azure Translator v3（`api.cognitive.microsofttranslator.com`，`Ocp-Apim-Subscription-Key`，区域可选）。设置页「微软翻译 Key / 区域」填写后立即生效。
- 另有免 Key 的 Edge 通道（`edge.microsoft.com/translate/auth` 取令牌），但**本机网络实测该端点返回 404**，因此不填 Key 时会提示「请到设置里填 Azure Key」，不会静默失败。
- 译文按逻辑块翻译：连续普通行合并成一个段落再翻，避免逐行机翻把一段话拆成碎片；标题 / 列表 / 引用保留前缀，代码围栏原样，表格逐单元格翻译。
- 缓存：`<游戏目录>/../.cubelauncher/cache/translation`，键为「通道 + 目标语言 + 原文」的 SHA-1。

下图为**本地模拟翻译服务**跑通的界面（用于验证渲染与结构保留；真实译文需填 Azure Key，样式与排版一致）：

![汉化简介](images/ui-mod-zh.png)

设置页（游戏目录、下载源、回落开关、线程/内存、Java 探测列表、**微软翻译 Key / 区域**）：

![设置](images/ui-settings.png)

---

## 1.2 可执行文件（免装 Java）

| 文件 | 平台 | 大小 | 说明 |
| --- | --- | --- | --- |
| `CubeLauncher.exe` | Windows x64 | 336 KB | 单文件 exe（launch4j 包装，jar 内嵌）。需要系统已装 Java 17+，或把 Java 放在同目录 `runtime\` 下 |
| `CubeLauncher-1.1.1-windows-x64-portable.zip` | Windows x64 | 43 MB | **解压即用**：`CubeLauncher.exe` + 自带 Java 17 运行时 `runtime\`，双击即开，不依赖系统 Java |
| `CubeLauncher-1.1.1-linux-x64.run` | Linux x64 | 59 MB | **单文件**自解压启动器：首次运行解压到 `~/.local/share/CubeLauncher-1.1.0`，之后直接启动，自带运行时 |
| `CubeLauncher-1.1.1-linux-x64.tar.gz` | Linux x64 | 59 MB | jpackage 应用镜像，解压后运行 `CubeLauncher/bin/CubeLauncher` |
| `CubeLauncher-1.1.1-android.apk` | Android 4.4+ | 117 KB | 手机版（debug 签名） |

```bash
# Linux 单文件
chmod +x CubeLauncher-1.1.1-linux-x64.run
./CubeLauncher-1.1.1-linux-x64.run

# Linux 解压版
tar xzf CubeLauncher-1.1.1-linux-x64.tar.gz && ./CubeLauncher/bin/CubeLauncher
```

Windows 便携版解压后目录：

```
CubeLauncher.exe          主程序
runtime\                  自带 Java 17（Adoptium Temurin JRE）
使用说明.txt              首次使用步骤（含 1.1.0 新功能）
CubeLauncherCLI.jar       命令行工具（用系统 Java 运行）
minecraft-versions.csv    全量版本清单
README.md / 安全评估.md / THIRD_PARTY_NOTICES.md / LICENSE
```

打包方式：Windows 用 launch4j 3.50 把 `CubeLauncher.jar` 包装成 GUI 型 exe（版本资源 1.1.0、图标、`runtime\` 优先探测）；Linux 用 JDK 17 的 `jpackage --type app-image` + `jlink` 生成自带运行时目录，再套一层自解压脚本变成单文件。macOS 的 `.app` / `.dmg` 必须在本机 macOS 上用 jpackage 生成，Linux 上无法交叉产出，故未提供。

Linux 单文件包实测启动（自带运行时，无需系统 Java）：

![打包产物运行](images/packaged-linux.png)

---

## 2. 快速开始（桌面端）

1. 安装 **Java 17 或更高版本**（<https://adoptium.net/>）。启动器也会在设置页提供「自动安装 JRE」。
2. 解压发布包，Windows 双击 `启动.bat`，Linux / macOS 执行：

   ```bash
   ./launch.sh
   ```

   也可以直接运行：

   ```bash
   java -jar CubeLauncher.jar
   ```

3. 首次使用：
   - 右上角选择下载源（国内推荐 **BMCLAPI** 或 **HKMC**）；
   - 点「刷新清单」，左侧出现全量版本列表；
   - 选中版本 →「下载并安装」→ 完成后「启动游戏」。

默认游戏目录 `~/.minecraft`（Windows 为 `C:\Users\<你>\.minecraft`），可在「设置」里改成任意目录，目录结构与官方启动器一致，可与其他启动器共用。

### 安装 Fabric

选中一个原版版本（如 1.20.1）→「安装 Fabric」→ 选择加载器版本（默认最新稳定）→ 安装。完成后版本列表会出现 `fabric-loader-<loader>-<game>`，选中即可启动，`mods/` 里的模组会被加载。

### 安装模组（含详情页）

「模组下载」页 → 填关键词（如 `sodium`）、游戏版本（如 `1.20.1`）、加载器（`fabric`）→「搜索模组」→ 选中条目：

- 直接「安装到 mods」：装该项目**最新兼容**版本；
- 或「查看详情」（双击行也可以）→ 在「版本」页筛选并选中**某一个具体版本**再下载。

---

## 3. 快速开始（手机端）

安装 `CubeLauncher-1.4.0-android.apk`（debug 签名，安装时需允许「未知来源」）。

手机版提供：版本清单、下载安装、Fabric 安装、Modrinth 模组搜索、**详情弹窗**（图标 + 简介汉化 + 图片 + 指定版本下载）、Java 运行时下载/自检、**自研图形层演示与自检**、启动参数导出。

图形层三步验证（1.4.0 新增）：

1. 设置页「下载 / 检查 Java 17 运行时」→ 完成后点「Java 运行时自检（原生 JVM）」，能看到 `17.x / aarch64 / OpenJDK …` 才算 JVM 真的起来了；
2. 点「图形层自检（EGL/GLES pbuffer，不需 Surface）」→ 弹窗里应是 `GFXDEMO PASS` 加上真实 `GL_VERSION / GL_RENDERER`（在 GL4ES 上会显示 `OpenGL ES 2.0 (gl4es …)` 一类）；
3. 点「图形层演示（把三角形画到本机屏幕）」→ 全屏 Surface 上出现旋转/呼吸的彩色三角形，面板显示 FPS 与逐帧日志。

任何一步失败，界面会写清卡在哪一步（拿不到 ANativeWindow / EGL 建 surface / 符号解析失败），不会假装成功。

- 模组列表：单击选中并显示简介，**长按或点「详情」**打开详情弹窗；
- 详情弹窗顶部横滑工具条：`汉化简介（微软翻译）` / `原文` / `项目网页`；
- 版本区：游戏版本下拉 + 版本行列表（版本号 / 游戏版本 / 加载器 / 日期 / 类型），每行右侧「下载」只装这一版。

**关于「启动」的边界（重要）**：1.4.0 起，Java 运行时（进程内 JVM）与图形层（GL4ES + 自写 GLFW/EGL 桩 + 自写 LWJGL3 兼容层）都已经是本 App 自己的实现，不再依赖 PojavLauncher / FCL 的二进制。但**让 Minecraft 本身渲染**还差第 3 块（LWJGL 符号补齐、OpenAL/STB 后端、启动接线），所以「启动游戏」目前仍然只做「完整下载 + 安装 + 参数生成」，并导出：

- `launch-<版本>.sh`：可直接执行的启动脚本（`JAVA` 变量替换为运行环境的 java）
- `launch-<版本>.json`：`command` 数组 + `gameDir`，便于注入运行环境

把游戏目录指向运行环境的 `.minecraft`（例如 `/storage/emulated/0/games/PojavLauncher/.minecraft`）时，下载的文件结构与它们完全一致，可直接被识别。

---

## 4. 镜像与回落策略

| 源 | 根地址 | 实测（本机网络） |
| --- | --- | --- |
| 官方 | `piston-meta.mojang.com` 等 | 可用 |
| BMCLAPI | `https://bmclapi2.bangbang93.com` | 可用（清单 200，maven 200；资源 CDN 部分节点在本机会被重定向到不可达域名，自动回落官方） |
| HKMC 主线路 | `https://bsmirror.hkmc.online` | 可用 |
| HKMC EO | `https://mirror.hkmc.online` | 可用（清单内部链接已被镜像改写） |
| Ferris | `https://granodiorite.ferris.love` | 可用（清单内仍是官方域名，由本启动器改写） |
| FastMirror | `https://download.fastmirror.net` | 清单路径 404，回落后可用；可在设置里填自定义路径前缀 |
| CERNET | `https://mirrors.cernet.edu.cn` | 该网络下 repository 未开放，回落后可用 |

改写规则：
- `piston-meta / launchermeta / launcher / piston-data` → 根地址 + 原路径
- `libraries.minecraft.net`、`maven.fabricmc.net` → 根地址 + `/maven/` + 路径
- `resources.download.minecraft.net` → 根地址 + `/assets/` + 路径
- `meta.fabricmc.net` → 根地址 + `/fabric-meta/` + 路径
- 未知域名 → 直接替换协议与主机，保留路径

任何改写结果都会经过 SHA-1 校验；校验不一致或连接失败即切到下一个候选（默认包含官方源），所以镜像规则猜错只会变慢，不会装坏。

---

## 5. 命令行（可选）

```bash
java -jar CubeLauncherCLI.jar mirrors          # 逐个测下载源
java -jar CubeLauncherCLI.jar list 1.20         # 搜索版本（--csv 导出全量清单）
java -jar CubeLauncherCLI.jar meta 1.20.1       # 查看版本元数据（主类/库数量/Java 需求）
java -jar CubeLauncherCLI.jar install 1.20.1    # 下载并安装
java -jar CubeLauncherCLI.jar plan 1.20.1       # 只打印启动命令
java -jar CubeLauncherCLI.jar launch 1.20.1 30  # 启动并观察 30 秒
java -jar CubeLauncherCLI.jar java              # 列出探测到的 Java
java -jar CubeLauncherCLI.jar fabric 1.20.1     # 列出 Fabric 加载器
java -jar CubeLauncherCLI.jar mods sodium 1.20.1 fabric
java -jar CubeLauncherCLI.jar project sodium             # 模组详情（图标/图片/许可/简介）
java -jar CubeLauncherCLI.jar modversions sodium 1.20.1  # 该游戏版本下的全部版本
java -jar CubeLauncherCLI.jar translate "Some text"      # 走微软翻译通道
java -jar CubeLauncherCLI.jar installmod sodium 1.20.1 fabric
```

游戏目录用系统属性指定：`-Dcubelauncher.home=/path/to/.minecraft`。
翻译 Key 存在 `<游戏目录>/../.cubelauncher/settings.json` 的 `translatorKey` / `translatorRegion`，也可以 `-Dcubelauncher.translator.endpoint=...` 指向自建/测试用端点。

---

## 6. 目录结构

```
cubelauncher/
├─ core/                      # 纯 Java 8 兼容引擎（桌面 + Android 共用）
│  └─ src/main/java/com/cubelauncher/core/
│     ├─ Json.java            # 零依赖 JSON 解析/序列化
│     ├─ Http.java            # HttpURLConnection 下载 + SHA-1 + POST
│     ├─ Mirror.java          # 7 个下载源与 URL 改写
│     ├─ DownloadTask.java    # 并发下载器 + 熔断 + 回落
│     ├─ Manifest.java        # 全量版本清单 + CSV 导出
│     ├─ VersionMeta.java     # 版本 JSON 解析与 inheritsFrom 合并
│     ├─ Library/Rules/Assets # 库、规则、资源
│     ├─ Installer.java       # 安装流水线
│     ├─ JavaRuntime.java     # Java 探测 + Adoptium JRE 安装
│     ├─ Launch.java          # 启动命令构建与进程启动
│     ├─ FabricInstaller.java # Fabric 派生版本
│     ├─ Modrinth/CurseForge  # 模组源（Project / VersionInfo / 图标 / 画廊）
│     ├─ Translator.java      # 微软翻译（Azure v3 + Edge 通道）+ 缓存
│     ├─ Markdown.java        # Markdown → HTML / 纯文本
│     ├─ ImageStore.java      # 图片字节缓存 + WebP→PNG 转换
│     └─ LauncherApi.java     # 门面
├─ desktop/                   # Swing 界面（Theme / MainFrame / ModDetailDialog / Main）
├─ android/                   # Android 工程（Gradle + Activity + ModDetailSheet + GfxDemoActivity）
│  └─ app/src/main/cpp/       #   cubejvm.c / GL4ES(vendored) / cubeglfw / cubelwjgl
├─ lwjgl-shim/                # 自写 org.lwjgl.* 兼容层（Java），编成 assets/lwjgl-cube.jar
├─ gfx-demo/                  # 图形层演示程序（编成 assets/gfxdemo.jar）
├─ scripts/                   # build.sh / pack-release.sh / gen-lwjgl-surface.sh
├─ tools/                     # 命令行与自测工具
├─ dist/                      # 发布包（jar / APK / CSV / 文档）
└─ docs/                      # 说明、安全评估、第三方声明、截图
```

---

## 7. 构建

桌面端（无需 Maven/Gradle）：

```bash
JAVA_HOME=/path/to/jdk17
$JAVA_HOME/bin/javac -encoding UTF-8 --release 17 -d build/classes \
  $(find core/src/main/java desktop/src/main/java -name "*.java")
$JAVA_HOME/bin/jar --create --file CubeLauncher.jar \
  --main-class com.cubelauncher.desktop.Main -C build/classes .
```

Android（需要 Android SDK 34 + Gradle 8.7）：

```bash
cd android
echo "sdk.dir=/path/to/android-sdk" > local.properties
gradle assembleDebug        # 产物 app/build/outputs/apk/debug/app-debug.apk
```

---

## 8. 自测记录

### 1.1.0 本轮新增功能（2026-12-29 实测，真实网络 + Xvfb 软渲染）

| 测试 | 方法 | 结果 |
| --- | --- | --- |
| 项目详情 | `Modrinth.project("sodium")` | 标题 Sodium、图标存在、画廊 6 张、简介 5416 字符、许可 `Polyform-Shield-1.0.0` |
| 全量版本 | `allVersions("sodium")` | **308 个**；筛选 1.20.1 后 **13 个**，首个 `mc1.20.1-0.5.13-fabric` |
| 图标显示 | 模组列表 24 行 | 全部显示真实图标（WebP→PNG 转换 + 缓存），无字母占位 |
| 图片页 | 详情 →「图片」 | 图标 + 6 张画廊缩略图全部加载；点开按 1600px 取原图，画面清晰 |
| 汉化 | 填 Key 走 mock 端点 / 不填 Key | 有 Key：段落合并、列表前缀、代码块保留，译后 53 行 / 28 块；无 Key：提示 Edge 通道 404 并引导填 Azure Key |
| 版本筛选 | 游戏版本输入 `1.20.1` | 308 → 13 条，更新日志与「下载 mc1.20.1-0.5.13-fabric」同步刷新 |
| 指定版本下载 | 点「下载 mc1.20.1-0.5.13-fabric」 | 落盘 `mods/sodium-fabric-0.5.13+mc1.20.1.jar`（971,552 B，750 条目，含 `fabric.mod.json`），状态栏提示成功 |
| Android 构建 | Gradle 8.7 + SDK 34 | `BUILD SUCCESSFUL`，APK 116 KB，`classes2.dex` 含 `ModDetailSheet`、`classes3.dex` 含 `modProject/imagePng/translateToChinese` |
| 打包产物 | jpackage app-image + 自带运行时 | 解压后直接启动，清单加载 936 个版本（截图 `images/packaged-linux.png`） |

### 1.1.1 修复记录（2026-12-29）

- **手机版白屏/只有留言区**：`weight()` 辅助方法只适用于横向容器（宽度 0 + weight），却被用在纵向容器的 `content`、`versionList`、`modList`、设置页 `ScrollView` 上，导致这些控件宽度被算成 0——版本清单加载成功（日志能看到 `已加载 936 个版本`）但界面上一片空白。
- 修复：新增 `weightV()`（宽度 MATCH_PARENT、高度 0 + weight）用于纵向容器，四处调用点改正；版本列表、模组列表、设置页恢复显示。
- 复测方式：真机安装 1.1.1 APK，切到「版本」应看到搜索框 + `共 936 个版本` + 列表行；「模组」「设置」两页同理。

### 1.0.0 基线（2026-12-28）

| 测试 | 方法 | 结果 |
| --- | --- | --- |
| 全量清单 | 7 个源逐一拉取 | 全部拿到 **936 个版本**；官方/BMCLAPI/HKMC 主/EO/Ferris 直连可用，FastMirror/CERNET 回落官方后可用 |
| 版本清单导出 | `list --csv` | 936 行，含名称/类型/发布时间/详情链接/SHA-1，Excel 可直接打开 |
| 版本详情 | `meta 1.20.1` | 主类 `net.minecraft.client.main.Main`、88 个库、Java 17、资源索引 5 |
| 完整安装 | `install 1.20.1` | 3655 个文件、约 624 MB，全部 SHA-1 通过 |
| 镜像熔断 | 安装过程中统计 | BMCLAPI 资源 CDN 不可达时累计 1344 次失败，全部自动回落官方，无一个文件损坏 |
| 原版启动 | Xvfb + 软件 OpenGL | 进入标题界面（截图 `images/mc-vanilla.png`） |
| Fabric 安装 | `fabric 1.20.1 0.20.1` | 派生版本 `fabric-loader-0.20.1-1.20.1` 安装成功，合并后 Java 需求 17、96 个库 |
| Fabric + 模组启动 | 下载 sodium 后启动派生版本 | 日志 `Loading 10 mods: - sodium 0.5.13+mc1.20.1`，进入标题界面（截图 `images/mc-fabric.png`） |

> 说明：本机为无 GPU 的 Linux 云主机，用 Xvfb + Mesa 软件渲染完成界面与启动验证；Windows / macOS 的窗口与系统集成未在此环境实测。前文「汉化简介」截图使用本地模拟翻译服务，仅验证渲染链路与结构保留，不代表微软真实译文。

---

## 9. 已知限制

1. **手机端还跑不了 Minecraft 本体**：JVM 与图形层已自研内置（`libcubejvm` / `libgl4es` / `libcubeglfw` / `libcubelwjgl` + `lwjgl-shim`），并能在手机上画三角形；但 Minecraft 1.20.1 需要的 LWJGL 符号面、OpenAL 音频、STBImage 解码、输入回调与启动接线尚未补齐，故「启动游戏」仍以导出参数为准（详见 `docs/手机运行层.md`）。
2. **仅离线登录**：用户名生成稳定 UUID，可进单人游戏与离线服务器；微软正版登录（OAuth）未实现，接口已留位。
3. **Forge / NeoForge 一键安装未做**：它们的安装器是自带处理逻辑的 jar，需要额外适配；当前支持原版 + Fabric，模组页支持按 forge/neoforge 过滤下载（供已有整合包使用）。
4. **汉化需要 Azure 翻译 Key**：免 Key 的 Edge 通道在部分网络（含本机）返回 404，程序会明确提示而不是假装成功。
5. **图片依赖第三方转换代理**：Modrinth 只给 WebP，Java 无法直接解码，目前走 `wsrv.nl` / `images.weserv.nl` 转 PNG；断网或代理不可用时图片位置显示占位，不影响下载与安装。
6. **FastMirror / CERNET 路径**：本机网络下这两个源的默认路径不可用，已按「替换根地址」实现并自动回落。
7. 大型整合包（数百个模组）的依赖自动解析未做，仅按单模组下载。

---

## 10. 许可

本项目代码采用 MIT 许可证，见 `LICENSE`。第三方服务与游戏内容的归属见 `THIRD_PARTY_NOTICES.md`，安全相关说明见 `安全评估.md`。
