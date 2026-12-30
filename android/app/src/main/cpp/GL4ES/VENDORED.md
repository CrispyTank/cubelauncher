# GL4ES Vendored 归属说明（第三方声明）

## 1. 上游来源

| 项目 | 内容 |
| --- | --- |
| 上游仓库 | <https://github.com/ptitSeb/gl4es> |
| 本地 vendored 副本 | `upstream/`（本目录下，由上游源码树复制；去除 `.git`，并裁剪非构建资产，见第 7 节） |
| 锁定 commit | `afa2a3466a91b6e84c284e95e7586107c4cbd869` |
| 提交日期 | 2026-12-19 08:41:22 +0100 |
| 提交者 | ptitSeb (Sebastien Chevalier) |
| 许可证 | MIT（上游 `upstream/LICENSE` 原文保留，未改动） |

## 2. 许可证与版权行

GL4ES 上游以 MIT 许可证发布，版权声明原文（摘自 `upstream/LICENSE`）：

```
Copyright (c) 2016-2018 Sebastien Chevalier
Copyright (c) 2013-2016 Ryan Hileman

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in
all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
THE SOFTWARE.
```

## 3. 本地改动清单

### 3.1 上游源码改动：无

`upstream/` 目录内的全部文件均为上游原样复制，**未做任何源码修改、补丁或裁剪**。
未对上游 C 源码、头文件、构建脚本（`upstream/CMakeLists.txt`、`upstream/src/CMakeLists.txt`、
`upstream/Android.mk`）做任何改动。

### 3.2 本目录新增的构建包裹文件（CubeLauncher 自研代码，MIT）

| 文件 | 作用 |
| --- | --- |
| `CMakeLists.txt` | 父工程 `add_subdirectory(GL4ES)` 场景下的包裹层：预设 `GL4ES_AS_LIB=ON`、`ANDROID=ON`、`NOX11=ON`、`USE_ANDROID_LOG=ON`，`add_subdirectory(upstream)`；把上游目标 `GL` 别名暴露为 `gl4es`，产物名改为 `libgl4es.so`（覆盖上游的 `.so.1` 后缀与版本号），链接 `log` / `dl` / `m`。 |
| `build_gl4es.sh` | 用 NDK 27 toolchain 对 `arm64-v8a` / `armeabi-v7a` / `x86_64` 三个 ABI 各执行一遍 CMake 配置 + Ninja 构建，产物归位到 `out/<abi>/libgl4es.so`。 |
| `check_symbols.sh` | 用 NDK `llvm-nm -D --defined-only` 校验每个 `.so` 导出的必查 GL 符号（GL 1.x 立即模式 + 常用 2.x/3.x 入口点，共 47 个），全命中打印 PASS，缺任一符号打印 FAIL 并以非零码退出。 |
| `VENDORED.md` | 本说明文件。 |

### 3.3 构建中间产物

`out/` 为脚本构建产物与中间目录，不参与源码分发；重新执行 `build_gl4es.sh` 即可幂等重建。

## 4. 产物用途

`libgl4es.so` 是桌面 OpenGL → OpenGL ES 的翻译层（GL4ES）：在 Android 设备上把桌面风格的
立即模式 / 固定管线 GL 调用翻译为设备 GLES 调用。在 CubeLauncher 手机端图形层中，它由自写的
LWJGL3 最小实现（`libcubelwjgl.so`）运行期经 `cube_window_get_proc` 按名解析入口点后调用，
不与自写窗口 / EGL 上下文桩（`libcubeglfw.so`）静态链接。

## 5. 合规声明

- 本目录仅纳入 GL4ES 这一份 MIT 第三方代码；未引入任何 GPL / LGPL 代码，未包含
  PojavLauncher / PojavLib 的源码或二进制。
- 上游 MIT 许可证义务（保留版权声明与许可证全文）通过保留 `upstream/LICENSE` 原文履行；
  本说明文件同步记录上游 commit 与本地改动，便于溯源与审计。
- CubeLauncher 自研包裹层（`CMakeLists.txt`、`build_gl4es.sh`、`check_symbols.sh`、
  本文件）按项目整体许可证以 MIT 发布。

## 6. 复现构建与校验

```bash
# 三 ABI 交叉编译（NDK 27，API 24，Ninja）
./build_gl4es.sh

# 符号校验（默认遍历 out/<abi>/libgl4es.so）
./check_symbols.sh
```

产物路径：

- `out/arm64-v8a/libgl4es.so`
- `out/armeabi-v7a/libgl4es.so`
- `out/x86_64/libgl4es.so`

## 7. 裁剪说明（仅删非构建资产，源码零改动）

为控制仓库体积，`upstream/` 相对上游删除了**不参与编译**的目录与文件，`src/`、`include/`、
`CMakeLists.txt`、`src/CMakeLists.txt`、`LICENSE`、`README.md`、`USAGE.md`、`COMPILE.md`、
`CHANGELOG.md`、`version.h` 等构建所需内容与上游逐字节一致（`diff -r` 对保留部分无差异）。

| 删除项 | 上游体积 | 用途 | 为何可删 |
| --- | --- | --- | --- |
| `traces/` | 约 46 MB | 上游自测用的 GL 调用轨迹 tar 包 | 只在 `GL4ES_AS_LIB=OFF` 的独立测试里用 |
| `refs/` | 约 1.9 MB | 上述轨迹的参考渲染图 | 同上 |
| `spec/` | 约 2.3 MB | OpenGL XML 规范（生成头文件用） | 生成好的头文件已在 `include/` 里 |
| `media/` | 约 0.5 MB | 文档截图 | 与构建无关 |
| `debian/`、`GL4ES.cbp` | 约 70 KB | Debian 打包与 Code::Blocks 工程 | 与 CMake 构建无关 |
| `tests/`、`test.cmake` | 约 12 KB | 独立图形测试脚本 | 上游 `GL4ES_AS_LIB=ON` 时在 `add_subdirectory(src)` 之后直接 `return()`，永不进入 |

以上删除不改变任何被编译的源码，也不改变导出符号集合（`check_symbols.sh` 三 ABI 仍为 47/47 PASS、
1223 个 `gl*` 导出）。若需完整上游树，按第 1 节的 commit 重新 `git clone` 即可。
