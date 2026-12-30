#!/bin/sh
# host 冒烟测试：构建 libcubeglfw.so → 编译测试程序 → xvfb-run 下跑通。
set -e

DIR="$(cd "$(dirname "$0")/.." && pwd)"
OUT_DIR="$DIR/build/host"
mkdir -p "$OUT_DIR"

# 1) 构建平台层 .so
sh "$DIR/build_host.sh"

# 2) 编译冒烟测试（链接产出的 .so，rpath 指向同目录）
CC="${CC:-gcc}"
$CC -std=c11 -O2 -Wall -Wextra \
    -I"$DIR/include" \
    "$DIR/test_host/test_egl_smoke.c" \
    -L"$OUT_DIR" -lcubeglfw \
    -Wl,-rpath,"$OUT_DIR" \
    -lEGL -lGLESv2 -lpthread -ldl -lm \
    -o "$OUT_DIR/test_egl_smoke"

# 3) xvfb-run 下执行（Mesa llvmpipe 软件渲染）
echo "---- running smoke test under xvfb-run ----"
xvfb-run -a "$OUT_DIR/test_egl_smoke"
