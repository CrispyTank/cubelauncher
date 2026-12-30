#!/bin/sh
# 本机 host 构建：gcc + Mesa EGL/GLES2，产出 build/host/libcubeglfw.so。
# 幂等；任一步失败即以非零码退出。
set -e

DIR="$(cd "$(dirname "$0")" && pwd)"
OUT_DIR="$DIR/build/host"
mkdir -p "$OUT_DIR"

CC="${CC:-gcc}"

$CC -std=c11 -O2 -fPIC -Wall -Wextra -DCUBE_HOST=1 \
    -I"$DIR/include" \
    "$DIR/egl_core.c" "$DIR/cube_window_host.c" \
    -shared -o "$OUT_DIR/libcubeglfw.so" \
    -lEGL -lGLESv2 -lpthread -ldl -lm

echo "build_host: $OUT_DIR/libcubeglfw.so"
