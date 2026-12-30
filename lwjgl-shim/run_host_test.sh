#!/usr/bin/env bash
#
# run_host_test.sh — host 端到端冒烟：编 jar + host 胶水，xvfb 下跑 GfxDemo。
#
# 平台库 libcubeglfw.so 查找顺序：
#   1. android/app/src/main/cpp/cubeglfw/build/host/libcubeglfw.so
#   2. android/app/src/main/cpp/cubelwjgl/build/host/libcubeglfw.so（本目录 host 桩）
#   3. build/host/libcubeglfw.so
#   4. LD_LIBRARY_PATH 中的目录
# 找不到平台库时明确打印 SKIP 并以 0 退出（不假装通过）。
#
# 用法：run_host_test.sh [pbuffer:320,240]
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
NATIVE_DIR="$ROOT_DIR/android/app/src/main/cpp/cubelwjgl/build/host"

JDK="${JAVA_HOME:-/home/user/jdk/jdk-17.0.21.1+2}"
if [ ! -x "$JDK/bin/java" ]; then
    echo "[host-test] ERROR: JDK not found at $JDK (set JAVA_HOME)" >&2
    exit 1
fi

# --- 编译 jar 与 host 胶水 ---
echo "[host-test] ==> build shim + demo jars"
"$SCRIPT_DIR/build.sh"

echo "[host-test] ==> build host native glue"
"$ROOT_DIR/android/app/src/main/cpp/cubelwjgl/build_host.sh"

# --- 定位平台库 libcubeglfw.so ---
PLATFORM_SO=""
candidates=(
    "$ROOT_DIR/android/app/src/main/cpp/cubeglfw/build/host/libcubeglfw.so"
    "$NATIVE_DIR/libcubeglfw.so"
    "$ROOT_DIR/build/host/libcubeglfw.so"
)
IFS=':' read -r -a ld_dirs <<< "${LD_LIBRARY_PATH:-}"
for d in "${ld_dirs[@]:-}"; do
    [ -n "$d" ] && candidates+=("$d/libcubeglfw.so")
done

for c in "${candidates[@]}"; do
    if [ -f "$c" ]; then
        PLATFORM_SO="$c"
        break
    fi
done

if [ -z "$PLATFORM_SO" ]; then
    echo "[host-test] SKIP: libcubeglfw.so not found (tried: ${candidates[*]}; LD_LIBRARY_PATH=${LD_LIBRARY_PATH:-unset})"
    exit 0
fi
echo "[host-test] platform lib: $PLATFORM_SO"

LWJGL_SO="$NATIVE_DIR/libcubelwjgl.so"
if [ ! -f "$LWJGL_SO" ]; then
    echo "[host-test] SKIP: libcubelwjgl.so not found at $LWJGL_SO"
    exit 0
fi

DEMO_ARG="${1:-pbuffer:320,240}"
CP="$SCRIPT_DIR/build/shim/gfxdemo.jar:$SCRIPT_DIR/build/shim/lwjgl-cube.jar"

echo "[host-test] ==> run GfxDemo $DEMO_ARG"
echo "[host-test] java=$JDK/bin/java library.path=$NATIVE_DIR"

# 优先 xvfb-run（host 无显示环境）；不可用时直接跑（pbuffer 不依赖 X）。
if command -v xvfb-run >/dev/null 2>&1; then
    EXEC=(xvfb-run -a "$JDK/bin/java")
else
    EXEC=("$JDK/bin/java")
fi

"${EXEC[@]}" \
    -Djava.library.path="$NATIVE_DIR" \
    -Dcubelwjgl.libpath="$LWJGL_SO" \
    -cp "$CP" \
    com.cubelauncher.gfx.GfxDemo "$DEMO_ARG"

RC=$?
echo "[host-test] exit=$RC"
exit "$RC"
