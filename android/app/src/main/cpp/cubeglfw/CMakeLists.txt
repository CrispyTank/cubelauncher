# libcubeglfw.so —— 自写 GLFW/EGL 窗口平台层
# 被顶层 cpp/CMakeLists.txt 通过 add_subdirectory(cubeglfw) 直接收录。
cmake_minimum_required(VERSION 3.22.1)
project(cubeglfw C)

set(CMAKE_C_STANDARD 11)
set(CMAKE_C_STANDARD_REQUIRED ON)

set(CUBEGLFW_SOURCES
    egl_core.c
)

if(ANDROID)
    list(APPEND CUBEGLFW_SOURCES cube_window_android.c)
else()
    list(APPEND CUBEGLFW_SOURCES cube_window_host.c)
endif()

add_library(cubeglfw SHARED ${CUBEGLFW_SOURCES})

target_include_directories(cubeglfw PUBLIC
    ${CMAKE_CURRENT_SOURCE_DIR}/include
)

target_compile_options(cubeglfw PRIVATE
    -O2 -fPIC -Wall -Wextra -fvisibility=default
)

find_library(EGL_LIB EGL)
find_library(GLES_LIB GLESv2)

target_link_libraries(cubeglfw
    ${EGL_LIB}
    ${GLES_LIB}
    dl
    m
)

if(ANDROID)
    # Android 的 pthread 在 libc 里，没有 -lpthread；libandroid 提供 ANativeWindow
    find_library(ANDROID_LIB android)
    find_library(LOG_LIB log)
    target_link_libraries(cubeglfw ${ANDROID_LIB} ${LOG_LIB})
else()
    target_link_libraries(cubeglfw pthread)
endif()
