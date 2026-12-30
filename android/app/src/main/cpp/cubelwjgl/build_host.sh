#!/usr/bin/env bash
#
# build_host.sh — 在 Linux host 上编出 libcubelwjgl.so（胶水层）与
# libcubeglfw.so（host 测试桩 EGL pbuffer 后端，仅供本机冒烟）。
#
# 幂等：重复执行覆盖产物；任一失败以非零退出。
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/../../../../.." && pwd)"
OUT_DIR="$SCRIPT_DIR/build/host"

JDK="${JAVA_HOME:-/home/user/jdk/jdk-17.0.21.1+2}"
if [ ! -x "$JDK/bin/javac" ]; then
    echo "[build_host] ERROR: JDK not found at $JDK (set JAVA_HOME)" >&2
    exit 1
fi

mkdir -p "$OUT_DIR"

echo "[build_host] JDK=$JDK"
echo "[build_host] output=$OUT_DIR"

# --- libcubelwjgl.so（JNI 胶水） ---
gcc -std=c11 -O2 -fPIC -Wall \
    -I"$JDK/include" -I"$JDK/include/linux" \
    -I"$SCRIPT_DIR/../cubeglfw/include" \
    -shared "$SCRIPT_DIR/cubelwjgl.c" "$SCRIPT_DIR/gl_glue.c" \
    -o "$OUT_DIR/libcubelwjgl.so" \
    -ldl -lpthread -lm

echo "[build_host] built libcubelwjgl.so"

# --- libcubeglfw.so（host 测试桩；正式产物由 cubeglfw 提供） ---
if [ -f "$SCRIPT_DIR/host_platform_stub.c" ]; then
    gcc -std=c11 -O2 -fPIC -Wall \
        -I"$SCRIPT_DIR/../cubeglfw/include" \
        -shared "$SCRIPT_DIR/host_platform_stub.c" \
        -o "$OUT_DIR/libcubeglfw.so" \
        -lEGL -lGLESv2 -lpthread
    echo "[build_host] built libcubeglfw.so (host stub)"
fi

ls -l "$OUT_DIR"
echo "[build_host] OK"
