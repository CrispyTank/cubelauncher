#!/usr/bin/env bash
#
# check_symbols.sh — 校验 libgl4es.so 导出的必查 GL 符号
#
# 用法：
#   ./check_symbols.sh                      # 遍历 out/<abi>/libgl4es.so 三个 ABI
#   ./check_symbols.sh path/to/lib.so ...   # 校验指定 .so
#
# 退出码：全部必查符号命中 → 0（打印 PASS）；任一缺失或文件不存在 → 非零（打印 FAIL）。

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
NDK_ROOT="${NDK_ROOT:-/home/user/android-sdk/ndk/27.0.12077973}"
NM="${NM:-${NDK_ROOT}/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-nm}"

# 必查符号清单：覆盖 GL 1.x 立即模式 + 常用 2.x/3.x 入口点
REQUIRED=(
    glClear glClearColor glViewport glEnable glDisable
    glBegin glEnd glVertex2f glVertex3f glColor3f glColor4f
    glMatrixMode glLoadIdentity glOrtho glReadPixels glGetString
    glGetError glGetIntegerv
    glGenBuffers glBindBuffer glBufferData
    glUseProgram glCreateShader glShaderSource glCompileShader glGetShaderiv
    glCreateProgram glAttachShader glLinkProgram glGetProgramiv
    glGenVertexArrays glBindVertexArray glDrawArrays glDrawElements
    glTexImage2D glTexParameteri glBindTexture
    glBlendFunc glDepthFunc glClearDepthf
    glPushMatrix glPopMatrix glTranslatef glRotatef glScalef
    glFinish glFlush
)

if [[ ! -x "${NM}" ]]; then
    echo "ERROR: llvm-nm not found: ${NM}" >&2
    exit 1
fi

if [[ $# -gt 0 ]]; then
    TARGETS=("$@")
else
    TARGETS=(
        "${SCRIPT_DIR}/out/arm64-v8a/libgl4es.so"
        "${SCRIPT_DIR}/out/armeabi-v7a/libgl4es.so"
        "${SCRIPT_DIR}/out/x86_64/libgl4es.so"
    )
    # out/ 是构建产物（不进版本库）；缺任何一个就先跑 build_gl4es.sh 编出来
    if [[ ! -f "${TARGETS[0]}" || ! -f "${TARGETS[1]}" || ! -f "${TARGETS[2]}" ]]; then
        echo "== out/ 缺 .so，先执行 build_gl4es.sh（三 ABI）=="
        bash "${SCRIPT_DIR}/build_gl4es.sh"
    fi
fi

overall_fail=0

for SO_FILE in "${TARGETS[@]}"; do
    echo "-------------------------------------------------------------------"
    if [[ ! -f "${SO_FILE}" ]]; then
        echo "FAIL: ${SO_FILE} not found"
        overall_fail=1
        continue
    fi

    # 动态符号表中已定义的符号；字段：地址 类型 名字（可能带 @版本后缀）
    if ! DEFINED="$("${NM}" -D --defined-only "${SO_FILE}" 2>/dev/null)"; then
        echo "FAIL: ${SO_FILE}: llvm-nm failed to read the dynamic symbol table"
        overall_fail=1
        continue
    fi

    missing=()
    for SYM in "${REQUIRED[@]}"; do
        if ! grep -Eq "^[[:space:]]*[0-9a-fA-F]+[[:space:]]+[TtWwBbDdRr][[:space:]]+${SYM}(@.*)?$" <<< "${DEFINED}"; then
            missing+=("${SYM}")
        fi
    done

    # 统计导出的 gl* 符号总数（类型为已定义的代码/数据/弱符号）
    GL_COUNT="$(printf '%s\n' "${DEFINED}" \
        | grep -Ec "^[[:space:]]*[0-9a-fA-F]+[[:space:]]+[TtWwBbDdRr][[:space:]]+gl[A-Za-z0-9_]")"

    if [[ ${#missing[@]} -eq 0 ]]; then
        echo "PASS: ${SO_FILE}"
        echo "      required symbols: ${#REQUIRED[@]}/${#REQUIRED[@]} present; exported gl* symbols: ${GL_COUNT}"
    else
        echo "FAIL: ${SO_FILE}"
        echo "      missing symbols (${#missing[@]}): ${missing[*]}"
        overall_fail=1
    fi
done

echo "-------------------------------------------------------------------"
if [[ ${overall_fail} -eq 0 ]]; then
    echo "RESULT: PASS (all targets satisfy the required symbol list)"
    exit 0
else
    echo "RESULT: FAIL (some target is missing required symbols)"
    exit 1
fi
