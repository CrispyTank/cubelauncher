#!/usr/bin/env bash
#
# build_gl4es.sh — 用 NDK 交叉编译 vendored GL4ES 为 libgl4es.so
#
# 覆盖 ABI：arm64-v8a / armeabi-v7a / x86_64
# 产物：out/<abi>/libgl4es.so
#
# 用法：
#   ./build_gl4es.sh                 # 三 ABI 全量构建
#   NDK_ROOT=... CMAKE_BIN=... ./build_gl4es.sh
#
# 幂等：每个 ABI 的构建目录在配置前清空；任一步失败立即非零退出。

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
OUT_ROOT="${SCRIPT_DIR}/out"

NDK_ROOT="${NDK_ROOT:-/home/user/android-sdk/ndk/27.0.12077973}"
CMAKE_BIN="${CMAKE_BIN:-/home/user/android-sdk/cmake/3.31.6/bin/cmake}"
TOOLCHAIN_FILE="${NDK_ROOT}/build/cmake/android.toolchain.cmake"
ANDROID_API_LEVEL="${ANDROID_API_LEVEL:-24}"

ABIS=(arm64-v8a armeabi-v7a x86_64)

if [[ ! -x "${CMAKE_BIN}" ]]; then
    echo "ERROR: cmake not found: ${CMAKE_BIN}" >&2
    exit 1
fi
if [[ ! -f "${TOOLCHAIN_FILE}" ]]; then
    echo "ERROR: NDK toolchain not found: ${TOOLCHAIN_FILE}" >&2
    exit 1
fi

NINJA_BIN="$(command -v ninja || true)"
if [[ -z "${NINJA_BIN}" ]]; then
    echo "ERROR: ninja not found in PATH" >&2
    exit 1
fi

mkdir -p "${OUT_ROOT}"

for ABI in "${ABIS[@]}"; do
    echo "==================================================================="
    echo "== Building GL4ES for ${ABI} (API ${ANDROID_API_LEVEL})"
    echo "==================================================================="

    BUILD_DIR="${OUT_ROOT}/${ABI}/build"
    SO_DIR="${OUT_ROOT}/${ABI}"
    SO_FILE="${SO_DIR}/libgl4es.so"

    # 幂等：清理上一次的中间产物
    rm -rf "${BUILD_DIR}"
    mkdir -p "${BUILD_DIR}" "${SO_DIR}"

    "${CMAKE_BIN}" \
        -S "${SCRIPT_DIR}" \
        -B "${BUILD_DIR}" \
        -G Ninja \
        -DCMAKE_TOOLCHAIN_FILE="${TOOLCHAIN_FILE}" \
        -DANDROID_ABI="${ABI}" \
        -DANDROID_PLATFORM="android-${ANDROID_API_LEVEL}" \
        -DANDROID_STL=none \
        -DCMAKE_BUILD_TYPE=Release \
        -DCMAKE_MAKE_PROGRAM="${NINJA_BIN}"

    "${CMAKE_BIN}" --build "${BUILD_DIR}" --config Release --parallel

    # 产物归位到 out/<abi>/libgl4es.so（构建目录内可能存在上游版本后缀副本，只取 libgl4es.so）
    if [[ ! -f "${BUILD_DIR}/libgl4es.so" ]]; then
        echo "ERROR: build finished but ${BUILD_DIR}/libgl4es.so not found" >&2
        find "${BUILD_DIR}" -maxdepth 2 -name 'libGL*' -o -name 'libgl4es*' >&2 || true
        exit 1
    fi
    cp -f "${BUILD_DIR}/libgl4es.so" "${SO_FILE}"

    SIZE="$(stat -c '%s' "${SO_FILE}")"
    echo "== [${ABI}] OK: ${SO_FILE} (${SIZE} bytes)"
done

echo "==================================================================="
echo "== All ABIs built:"
for ABI in "${ABIS[@]}"; do
    SO_FILE="${OUT_ROOT}/${ABI}/libgl4es.so"
    SIZE="$(stat -c '%s' "${SO_FILE}")"
    echo "==   ${ABI}: ${SO_FILE} (${SIZE} bytes)"
done
echo "==================================================================="
