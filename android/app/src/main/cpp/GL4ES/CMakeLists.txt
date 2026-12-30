# CubeLauncher — GL4ES vendored 构建包裹层
#
# 本目录仅做 CMake 包裹与构建脚本，upstream/ 内的上游源码保持原样、未做任何
# 修改（改动清单见同目录 VENDORED.md）。
#
# 父工程约定：
#   - 父 CMakeLists.txt 已 add_subdirectory(GL4ES)；
#   - 本目录需提供名为 gl4es 的目标（父工程 add_dependencies(... gl4es)）；
#   - 最终产物文件名必须为 libgl4es.so。

cmake_minimum_required(VERSION 3.22.1)
# 允许在本目录对上游 src/ 子目录中定义的目标 GL 调用 target_link_libraries（CMP0079）
cmake_policy(SET CMP0079 NEW)

# ---- 1. 上游选项：作为子工程编入，关闭 X11/GLX，使用 Android 日志 -------------
# 用 CACHE FORCE 预设，上游 option() 定义时不会覆盖已有缓存值。
set(GL4ES_AS_LIB ON  CACHE BOOL "Build GL4ES as part of another CMake project" FORCE)
set(ANDROID      ON  CACHE BOOL "Targeting an Android device" FORCE)
set(NOX11        ON  CACHE BOOL "Do not use X11" FORCE)
set(USE_ANDROID_LOG ON CACHE BOOL "Use Android log instead of stdio" FORCE)

# ---- 2. 引入上游源码子工程 ---------------------------------------------------
# 第二个参数显式指定二进制目录，避免上游中间产物落到父工程顶层构建目录。
add_subdirectory(upstream "${CMAKE_CURRENT_BINARY_DIR}/upstream-build")

# ---- 3. 目标与产物改名 --------------------------------------------------------
# 上游目标名为 GL。这里对外暴露别名 gl4es，满足父工程 add_dependencies(gl4es)。
add_library(gl4es ALIAS GL)

# 覆盖上游设置：
#   - 上游在 Linux/Android 下把 SUFFIX 设为 ".so.1"，这里改回 ".so"；
#   - 清空 SOVERSION/VERSION，避免生成 libgl4es.so.1 之类的版本符号链接；
#   - 产物输出到当前二进制目录，不使用上游 standalone 模式下的 lib/ 绝对路径，
#     保证 Gradle 打包链路能收集到 .so。
set_target_properties(GL PROPERTIES
    OUTPUT_NAME "gl4es"
    PREFIX      "lib"
    SUFFIX      ".so"
    SOVERSION   ""
    VERSION     ""
    LIBRARY_OUTPUT_DIRECTORY "${CMAKE_CURRENT_BINARY_DIR}"
    RUNTIME_OUTPUT_DIRECTORY "${CMAKE_CURRENT_BINARY_DIR}"
)

# ---- 4. 链接库 ---------------------------------------------------------------
# 上游 src/CMakeLists.txt 仅在 CMAKE_SYSTEM_NAME 匹配 "Linux" 时链接 m/dl，
# Android（系统名 "Android"）分支不会自动链接，这里补齐 log + dl + m。
find_library(GL4ES_LOG_LIB log)
target_link_libraries(GL
    ${GL4ES_LOG_LIB}
    dl
    m
)
