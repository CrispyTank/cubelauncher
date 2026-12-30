# cubelwjgl — CubeLauncher 自研 LWJGL3 JNI 胶水层（libcubelwjgl.so）
#
# 构建期不静态链接 libcubeglfw / libGL4ES；胶水运行期 dlopen 平台层，
# GL 符号经 cube_window_get_proc 解析。本目录被顶层 cpp/CMakeLists.txt
# add_subdirectory 吃下，不要在本文件改顶层目标。

cmake_minimum_required(VERSION 3.22.1)
project(cubelwjgl C)

set(CMAKE_C_STANDARD 11)
set(CMAKE_C_STANDARD_REQUIRED ON)
set(CMAKE_C_FLAGS "${CMAKE_C_FLAGS} -O2 -fPIC -Wall")

add_library(cubelwjgl SHARED
    cubelwjgl.c
    gl_glue.c)

target_include_directories(cubelwjgl PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}/../cubeglfw/include)

# Android 上只链接 dl / log / m（运行期 dlopen 平台层，不静态链接 cubeglfw / GL4ES）；
# host 直编走 build_host.sh，不经过本文件。
find_library(log-lib log)
if(log-lib)
    target_link_libraries(cubelwjgl ${log-lib})
endif()
target_link_libraries(cubelwjgl dl m)
