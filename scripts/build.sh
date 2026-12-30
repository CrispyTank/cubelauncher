#!/usr/bin/env bash
# CubeLauncher 构建脚本（桌面 jar + 手机 APK + 图形层校验）
#
#   scripts/build.sh desktop   # core+desktop+tools 三个 jar
#   scripts/build.sh android   # lwjgl-shim/gfx-demo jar + gradle assembleDebug
#   scripts/build.sh gfx-check # GL4ES / 窗口桩 / 胶水 的符号与 host 冒烟
#   scripts/build.sh all       # 上面三件事
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

JDK="${JDK:-/home/user/jdk/jdk-17.0.21.1+2}"
ANDROID_HOME="${ANDROID_HOME:-/home/user/android-sdk}"
GRADLE="${GRADLE:-/home/user/gradle/gradle-8.7/bin/gradle}"
JAVAC="$JDK/bin/javac"
JAR="$JDK/bin/jar"

build_desktop() {
  echo "== 桌面端 jar =="
  rm -rf build/classes build/cli-classes
  mkdir -p build/classes build/cli-classes
  "$JAVAC" -encoding UTF-8 --release 17 -d build/classes \
    $(find core/src/main/java desktop/src/main/java -name "*.java")
  "$JAR" --create --file build/CubeLauncher.jar \
    --main-class com.cubelauncher.desktop.Main -C build/classes .

  "$JAVAC" -encoding UTF-8 --release 17 -d build/cli-classes \
    $(find core/src/main/java tools/src/main/java -name "*.java")
  "$JAR" --create --file build/CubeLauncherCLI.jar \
    --main-class com.cubelauncher.tools.Cli -C build/cli-classes .
  ls -l build/CubeLauncher.jar build/CubeLauncherCLI.jar
}

build_android() {
  echo "== 图形层 Java 包（lwjgl-shim + gfx-demo）=="
  bash lwjgl-shim/build.sh android

  echo "== gradle assembleDebug =="
  ( cd android
    echo "sdk.dir=$ANDROID_HOME" > local.properties
    JAVA_HOME="$JDK" "$GRADLE" --no-daemon -q assembleDebug )
  ls -l android/app/build/outputs/apk/debug/app-debug.apk
}

gfx_check() {
  echo "== GL4ES 符号校验（三 ABI）=="
  bash android/app/src/main/cpp/GL4ES/check_symbols.sh
  echo "== 窗口桩 host 冒烟（xvfb + Mesa EGL/GLES2）=="
  bash android/app/src/main/cpp/cubeglfw/test_host/run_host_test.sh | tail -5
  echo "== LWJGL 兼容层 host 端到端（pbuffer + 着色器三角形 + 像素回读）=="
  bash lwjgl-shim/run_host_test.sh | tail -12
}

case "${1:-all}" in
  desktop) build_desktop ;;
  android) build_android ;;
  gfx-check) gfx_check ;;
  all) build_desktop; build_android; gfx_check ;;
  *) echo "用法: $0 [desktop|android|gfx-check|all]"; exit 2 ;;
esac
