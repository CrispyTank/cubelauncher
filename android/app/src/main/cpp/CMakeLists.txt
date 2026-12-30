cmake_minimum_required(VERSION 3.22.1)
project(cubelauncher_native C)

set(CMAKE_C_FLAGS "${CMAKE_C_FLAGS} -O2 -fPIC -Wall")
set(CMAKE_C_STANDARD 11)

# libcubejvm.so —— 进程内拉起 Android JRE（第 1 块，已有）
# 同时负责把 Java Surface 转成 ANativeWindow*（图形层入口），所以也要 libandroid。
add_library(cubejvm SHARED cubejvm.c)
find_library(log-lib log)
find_library(android-lib android)
target_link_libraries(cubejvm ${log-lib} ${android-lib} dl)

# 第 2 块：图形层
#   libgl4es.so     桌面 GL → GLES 翻译层（上游 MIT，vendored）
#   libcubeglfw.so  自写窗口 / EGL 上下文 / 输入平台层
#   libcubelwjgl.so 自写 LWJGL3 JNI 胶水
add_subdirectory(GL4ES)
add_subdirectory(cubeglfw)
add_subdirectory(cubelwjgl)

# 胶水层运行期 dlopen 平台层与 GL4ES，这里只表达构建顺序（不静态链接进胶水层）
add_dependencies(cubelwjgl cubeglfw gl4es)
target_link_libraries(cubelwjgl ${log-lib} dl android)
