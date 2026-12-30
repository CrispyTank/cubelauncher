#!/usr/bin/env bash
#
# build.sh — 编译 CubeLauncher 自研 LWJGL shim 与 GfxDemo。
#
# 产物：
#   lwjgl-shim/build/shim/lwjgl-cube.jar   org.lwjgl.* 兼容层
#   lwjgl-shim/build/shim/gfxdemo.jar      com.cubelauncher.gfx.GfxDemo
#
# 用法：
#   build.sh              仅编 jar
#   build.sh android      编完把两个 jar 拷到 android/app/src/main/assets/
#
# 幂等；失败非零退出。
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
OUT_DIR="$SCRIPT_DIR/build/shim"
CLASSES_DIR="$OUT_DIR/classes"

JDK="${JAVA_HOME:-/home/user/jdk/jdk-17.0.21.1+2}"
if [ ! -x "$JDK/bin/javac" ]; then
    echo "[build] ERROR: JDK not found at $JDK (set JAVA_HOME)" >&2
    exit 1
fi
JAVAC="$JDK/bin/javac"
JAR="$JDK/bin/jar"
JAVAP="$JDK/bin/javap"

SHIM_SRC="$SCRIPT_DIR/src/main/java"
DEMO_SRC="$ROOT_DIR/gfx-demo/src/main/java"

rm -rf "$OUT_DIR"
mkdir -p "$CLASSES_DIR"

echo "[build] JDK=$JDK"

# --- 收集源码 ---
SHIM_SOURCES="$(find "$SHIM_SRC" -name '*.java' | sort)"
DEMO_SOURCES="$(find "$DEMO_SRC" -name '*.java' | sort)"

# --- 编译 shim ---
echo "[build] compiling shim ($(echo "$SHIM_SOURCES" | wc -l) files)"
# shellcheck disable=SC2086
$JAVAC --release 17 -d "$CLASSES_DIR" $SHIM_SOURCES

# --- 编译 demo（classpath 指向 shim classes） ---
echo "[build] compiling gfx-demo ($(echo "$DEMO_SOURCES" | wc -l) files)"
# shellcheck disable=SC2086
$JAVAC --release 17 -cp "$CLASSES_DIR" -d "$CLASSES_DIR" $DEMO_SOURCES

# --- 打 jar ---
( cd "$CLASSES_DIR" && "$JAR" cf "$OUT_DIR/lwjgl-cube.jar" org )
( cd "$CLASSES_DIR" && "$JAR" cf "$OUT_DIR/gfxdemo.jar" com )

# --- 统计类数 / 方法数 ---
SHIM_CLASSES="$(find "$CLASSES_DIR/org" -name '*.class' | wc -l)"
DEMO_CLASSES="$(find "$CLASSES_DIR/com" -name '*.class' | wc -l)"

count_methods() {
    local root="$1"
    local total=0
    while IFS= read -r cls; do
        rel="${cls#$CLASSES_DIR/}"
        rel="${rel%.class}"
        rel="${rel//\//.}"
        n="$("$JAVAP" -p -classpath "$CLASSES_DIR" "$rel" 2>/dev/null | grep -c '(' || true)"
        total=$((total + n))
    done < <(find "$root" -name '*.class')
    echo "$total"
}

SHIM_METHODS="$(count_methods "$CLASSES_DIR/org")"
DEMO_METHODS="$(count_methods "$CLASSES_DIR/com")"

echo "[build] lwjgl-cube.jar: classes=$SHIM_CLASSES methods=$SHIM_METHODS"
echo "[build] gfxdemo.jar:    classes=$DEMO_CLASSES methods=$DEMO_METHODS"

# --- 可选：拷贝到 Android assets ---
if [ "${1:-}" = "android" ]; then
    ASSETS="$ROOT_DIR/android/app/src/main/assets"
    mkdir -p "$ASSETS"
    cp "$OUT_DIR/lwjgl-cube.jar" "$ASSETS/lwjgl-cube.jar"
    cp "$OUT_DIR/gfxdemo.jar" "$ASSETS/gfxdemo.jar"
    echo "[build] copied jars to $ASSETS"
fi

ls -l "$OUT_DIR"/*.jar
echo "[build] OK"
