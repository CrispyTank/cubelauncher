# 第三方声明 / THIRD-PARTY NOTICES

CubeLauncher 1.4.0

## 1. 本项目代码

本仓库全部源代码（`core/`、`desktop/`、`android/`、`tools/`、`lwjgl-shim/`、`gfx-demo/`）为原创实现，采用 **MIT License**（见 `LICENSE`）。
运行时**没有打包任何第三方 Java 库**：JSON 解析、HTTP 下载、SHA-1 校验、ZIP/TAR 解压、启动参数构建均为手写实现。

手机端图形层（1.4.0 起）同样以自研为主：

| 组件 | 来源 | 许可证 |
| --- | --- | --- |
| `libgl4es.so`（桌面 GL → GLES 翻译） | 上游 GL4ES，vendored，未改源码（见 `android/app/src/main/cpp/GL4ES/VENDORED.md`） | **MIT**，全文见 `docs/LICENSES/GL4ES-MIT.txt` |
| `libcubeglfw.so`（窗口 / EGL 上下文 / 输入事件队列） | 本项目自写纯 C，未使用 GLFW/GLX 上游代码 | MIT |
| `libcubelwjgl.so`（LWJGL3 JNI 胶水） | 本项目自写纯 C | MIT |
| `org.lwjgl.*` 兼容层（`lwjgl-shim/`） | 本项目自写纯 Java，按 LWJGL3 的公开 API 签名实现 | MIT |

**没有使用任何 GPL 代码**：PojavLauncher / PojavLib 的源码与二进制都不参与构建，也不随包分发。

## 2. 商标与游戏内容

- **Minecraft** 是 Mojang Studios / Microsoft 的商标与版权作品。
- 本项目是**非官方**第三方启动器，与 Mojang、Microsoft、BMCLAPI、HKMC、Ferris、FastMirror、CERNET、FabricMC、Modrinth、CurseForge、Adoptium 均无隶属或背书关系。
- 本项目**不包含、不再分发**任何 Minecraft 客户端、资源文件、库文件；这些内容在用户设备上从公开源下载，其版权归原权利人所有。
- 使用本项目下载与运行游戏，仍需遵守 Minecraft 最终用户许可协议（EULA）。

## 3. 使用的公开服务

| 服务 | 用途 | 条款 / 说明 |
| --- | --- | --- |
| Mojang 版本元数据与资源分发（`piston-meta` / `libraries` / `resources`） | 清单、版本 JSON、库、资源 | Mojang 公开接口；使用需遵守 Minecraft EULA |
| BMCLAPI（`bmclapi2.bangbang93.com`） | 下载镜像 | 由 BMCLAPI 社区维护，按其公开说明使用 |
| HKMC 镜像（`bsmirror.hkmc.online`、`mirror.hkmc.online`） | 下载镜像 | 按其公开说明使用 |
| Ferris 镜像（`granodiorite.ferris.love`，资源缓存在 Cloudflare R2） | 下载镜像 | 按其公开说明使用 |
| FastMirror（`download.fastmirror.net`） | 下载镜像 | 按其公开说明使用 |
| CERNET 镜像（`mirrors.cernet.edu.cn`） | 下载镜像 | 仅校园网环境通常开放，按其镜像站规则使用 |
| Fabric Meta / Fabric Maven（`meta.fabricmc.net`、`maven.fabricmc.net`） | Fabric 加载器与库 | Fabric 项目采用 Apache-2.0 等许可；本项目只调用其公开接口，不打包其代码 |
| Modrinth API（`api.modrinth.com`、`cdn.modrinth.com`） | 模组搜索与下载 | Modrinth 公开 API；模组本身许可由各作者决定 |
| CurseForge API（`api.curseforge.com`，需用户自备 Key） | 模组检索 | 受 CurseForge 第三方 API 条款约束 |
| Microsoft Translator（Azure Translator v3，用户自备 Key；另含免 Key 的 Edge 通道） | 模组简介汉化 | 受 Microsoft Azure 服务条款约束；本项目只发送公开简介文本，不打包其 SDK |
| wsrv.nl / images.weserv.nl（开源图片代理，运行于 Cloudflare） | WebP → PNG 转换 | 公开免费服务；本项目只传图片 URL，不声明其可用性保证 |
| Adoptium / Eclipse Temurin（`api.adoptium.net`） | 可选下载 JRE | Temurin 二进制以 **GPLv2 + Classpath Exception** 分发；本项目仅调用下载接口，不打包 JRE |

## 4. 下载内容的许可

- 用户下载的模组、整合包、资源包，其许可证由各自作者规定，本项目不做二次分发。
- 用户下载的 JRE 受 GPLv2+CE 约束，保存在游戏目录 `runtime/` 下，可自行替换或删除。
- 1.2.0 起手机端的 Java 运行时来自 **PojavLauncherTeam/android-openjdk-build-multiarch**（GPLv2 + Classpath Exception），按设备 ABI 在运行时下载，不随 APK 分发；下载地址写在 `AndroidJre.java` 里，可自行替换。

## WE Loader（运行期下载，不随包分发）

- WE Loader 由 CrispyTank/we_loader 发布，自有代码 MIT；其中 vendored 的 Weave 框架使用 Weave Custom License（LicenseRef-Weave-Custom，仓库 <https://github.com/CrispyTank/weave>）。
- CubeLauncher 只在用户点击「安装 WE Loader」时下载官方 `WE-Loader-2.5.0-dist.zip`，解压到用户自己的游戏目录，并校验分发包声明的 jar SHA-1；本仓库不包含、不派生其源码。
- 分发包自带的 LICENSE / LICENSES / THIRD_PARTY_NOTICES 会随解压保留在游戏目录，义务由该分发包自身承担。
- 本项目提供的 `minecraft-versions.csv` 仅包含版本号、类型、时间与官方详情链接等元数据，不含游戏内容。

## 5. 图标

`logo.png`、APK 图标为项目自制（炭灰底 + 橙色等轴立方体），未使用任何第三方素材。

## 6. 合规提示

- 若将本项目用于商业分发，请自行确认各镜像站与 API 的使用条款，并替换为自己的 UA 标识与联系信息。
- 本项目不提供任何绕过正版验证的能力；离线模式仅适用于单人游戏与允许离线登录的服务器。
