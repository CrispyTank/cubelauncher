#!/usr/bin/env bash
#
# build_android.sh — 用 NDK 工具链为三个 ABI 编出 libcubelwjgl.so，并做
# JNI 符号集合比对：jar 里每个 native 方法都必须在 .so 导出符号中出现。
#
# 用法：build_android.sh [lwjgl-cube.jar]
# 幂等；任一编译失败或符号缺失以非零退出。
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/../../../../../.." && pwd)"

NDK="${ANDROID_NDK_HOME:-${ANDROID_HOME:-/home/user/android-sdk/ndk/27.0.12077973}}"
if [ ! -d "$NDK" ]; then
    echo "[build_android] ERROR: NDK not found at $NDK" >&2
    exit 1
fi

TOOLCHAIN="$NDK/toolchains/llvm/prebuilt/linux-x86_64"
if [ ! -d "$TOOLCHAIN" ]; then
    TOOLCHAIN="$(ls -d "$NDK"/toolchains/llvm/prebuilt/* 2>/dev/null | head -1)"
fi
if [ ! -d "$TOOLCHAIN" ]; then
    echo "[build_android] ERROR: NDK toolchain not found under $NDK/toolchains/llvm/prebuilt" >&2
    exit 1
fi

API=21
OUT_BASE="$SCRIPT_DIR/build/android"
mkdir -p "$OUT_BASE"

ABI_TRIPLE=(
    "arm64-v8a:aarch64-linux-android"
    "armeabi-v7a:armv7a-linux-androideabi"
    "x86_64:x86_64-linux-android"
)

echo "[build_android] NDK=$NDK"
echo "[build_android] toolchain=$TOOLCHAIN"

for entry in "${ABI_TRIPLE[@]}"; do
    ABI="${entry%%:*}"
    TRIPLE="${entry##*:}"
    CC="$TOOLCHAIN/bin/${TRIPLE}${API}-clang"
    OUT_DIR="$OUT_BASE/$ABI"
    mkdir -p "$OUT_DIR"

    if [ ! -x "$CC" ]; then
        echo "[build_android] ERROR: compiler not found: $CC" >&2
        exit 1
    fi

    echo "[build_android] compiling $ABI ($CC)"
    "$CC" -std=c11 -O2 -fPIC -Wall \
        -I"$SCRIPT_DIR/../cubeglfw/include" \
        -shared "$SCRIPT_DIR/cubelwjgl.c" "$SCRIPT_DIR/gl_glue.c" \
        -o "$OUT_DIR/libcubelwjgl.so" \
        -ldl -llog -lm

    SIZE="$(stat -c '%s' "$OUT_DIR/libcubelwjgl.so")"
    echo "[build_android] $ABI libcubelwjgl.so size=${SIZE} bytes"
done

# --- JNI 符号比对 ---
JAR="${1:-$ROOT_DIR/lwjgl-shim/build/shim/lwjgl-cube.jar}"
if [ ! -f "$JAR" ]; then
    echo "[build_android] WARN: jar not found ($JAR); skip symbol comparison" >&2
    exit 0
fi

JDK="${JAVA_HOME:-/home/user/jdk/jdk-17.0.21.1+2}"
JAVAP="$JDK/bin/javap"
NM="$TOOLCHAIN/bin/llvm-nm"
[ -x "$NM" ] || NM="nm"

# 收集 jar 中所有 native 方法，生成期望 JNI 符号名。
EXPECTED="$(mktemp)"
trap 'rm -f "$EXPECTED"' EXIT

"$JAVAP" -p -classpath "$JAR" \
    org.lwjgl.system.MemoryUtil \
    org.lwjgl.glfw.GLFW \
    org.lwjgl.glfw.CubeWindowBridge \
    org.lwjgl.opengl.GL \
    org.lwjgl.opengl.GL11 \
    org.lwjgl.opengl.GL20 \
    org.lwjgl.opengl.GL30 2>/dev/null \
  | awk '
      /native/ {
        # 取方法名：标识符紧跟在 final/public/static 之后、括号之前
        for (i = 1; i <= NF; i++) {
          if ($i ~ /^[A-Za-z_][A-Za-z0-9_]*\(/) {
            name = $i; sub(/\(.*/, "", name);
            print name;
            break;
          }
        }
      }' > /tmp/lwjgl-native-methods.txt

# 类名 → JNI 段（包名/类名路径转下划线）
declare -A CLASS_SEG=(
    ["org.lwjgl.system.MemoryUtil"]="org_lwjgl_system_MemoryUtil"
    ["org.lwjgl.glfw.GLFW"]="org_lwjgl_glfw_GLFW"
    ["org.lwjgl.glfw.CubeWindowBridge"]="org_lwjgl_glfw_CubeWindowBridge"
    ["org.lwjgl.opengl.GL"]="org_lwjgl_opengl_GL"
    ["org.lwjgl.opengl.GL11"]="org_lwjgl_opengl_GL11"
    ["org.lwjgl.opengl.GL20"]="org_lwjgl_opengl_GL20"
    ["org.lwjgl.opengl.GL30"]="org_lwjgl_opengl_GL30"
)

# 重新跑 javap，带类名上下文生成符号
: > "$EXPECTED"
for cls in "${!CLASS_SEG[@]}"; do
    seg="${CLASS_SEG[$cls]}"
    "$JAVAP" -p -classpath "$JAR" "$cls" 2>/dev/null \
      | awk -v seg="$seg" '
          /native/ {
            for (i = 1; i <= NF; i++) {
              if ($i ~ /^[A-Za-z_][A-Za-z0-9_]*\(/) {
                name = $i; sub(/\(.*/, "", name);
                print "Java_" seg "_" name;
                break;
              }
            }
          }' >> "$EXPECTED"
done

TOTAL="$(wc -l < "$EXPECTED")"
echo "[build_android] expected JNI symbols: $TOTAL"

FAIL=0
for entry in "${ABI_TRIPLE[@]}"; do
    ABI="${entry%%:*}"
    SO="$OUT_BASE/$ABI/libcubelwjgl.so"
    "$NM" -D --defined-only "$SO" | awk '{print $NF}' | sort -u > /tmp/lwjgl-actual-syms.txt
    MISSING=""
    while read -r sym; do
        [ -z "$sym" ] && continue
        if ! grep -qFx "$sym" /tmp/lwjgl-actual-syms.txt; then
            MISSING="$MISSING $sym"
        fi
    done < "$EXPECTED"
    if [ -n "$MISSING" ]; then
        echo "[build_android] FAIL $ABI missing symbols:$MISSING" >&2
        FAIL=1
    else
        echo "[build_android] OK $ABI: all $TOTAL JNI symbols present"
    fi
done

if [ "$FAIL" -ne 0 ]; then
    echo "[build_android] FAILED: JNI symbol mismatch" >&2
    exit 1
fi
echo "[build_android] OK"
