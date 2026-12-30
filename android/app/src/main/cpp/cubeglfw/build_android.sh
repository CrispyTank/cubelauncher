#!/bin/sh
# Android NDK 交叉编译：arm64-v8a / armeabi-v7a / x86_64 三 ABI。
# 产出 out/<abi>/libcubeglfw.so，并打印大小与 cube_window_* 导出符号数。
# 不跑 gradle；仅命令行编译。
set -e

DIR="$(cd "$(dirname "$0")" && pwd)"
NDK="${NDK:-/home/user/android-sdk/ndk/27.0.12077973}"
PREBUILT="$NDK/toolchains/llvm/prebuilt/linux-x86_64"
BIN="$PREBUILT/bin"
SYSROOT="$PREBUILT/sysroot"
OUT_ROOT="$DIR/out"

ABIS="arm64-v8a armeabi-v7a x86_64"

build_abi() {
    abi="$1"
    cc="$2"
    out_dir="$OUT_ROOT/$abi"
    mkdir -p "$out_dir"

    "$BIN/$cc" -std=c11 -O2 -fPIC -Wall -Wextra -fvisibility=default \
        --sysroot "$SYSROOT" \
        -I"$DIR/include" \
        "$DIR/egl_core.c" "$DIR/cube_window_android.c" \
        -shared -Wl,-z,max-page-size=16384 \
        -o "$out_dir/libcubeglfw.so" \
        -lEGL -lGLESv2 -landroid -llog -ldl -lm -pthread

    size=$(stat -c%s "$out_dir/libcubeglfw.so")
    syms=$("$BIN/llvm-nm" -D "$out_dir/libcubeglfw.so" 2>/dev/null \
           | grep -c ' T cube_window_' || true)
    echo "[$abi] libcubeglfw.so  ${size} bytes  cube_window_* exported symbols: ${syms}"
}

build_abi arm64-v8a    aarch64-linux-android21-clang
build_abi armeabi-v7a armv7a-linux-androideabi21-clang
build_abi x86_64       x86_64-linux-android21-clang

echo "build_android: 输出目录 $OUT_ROOT"
