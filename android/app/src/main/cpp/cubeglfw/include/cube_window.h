/*
 * cube_window.h —— CubeLauncher 自研图形平台层契约（GLFW/EGL 窗口桩）
 *
 * 这是「平台层」与「LWJGL 胶水层」之间唯一的 ABI 契约：
 *   - cubeglfw（libcubeglfw.so）：窗口 / EGL-GLES 上下文 / Swap / 输入事件队列 / GL 符号解析
 *   - cubelwjgl（libcubelwjgl.so）：把 org.lwjgl.* 的 native 方法转成对下面的调用
 *
 * 两个库都只导出本头文件声明的 C 符号（外加 JNI 符号），互相之间不静态链接，
 * 胶水层运行期 dlopen("libcubeglfw.so")，因此同一份胶水代码既能在 Android 上配
 * ANativeWindow 后端，也能在 Linux 主机上配 EGL pbuffer 后端做冒烟测试。
 *
 * 设计约束：
 *   - 不使用任何 GPL 代码（PojavLauncher / PojavLib 的源码与二进制都不参与）。
 *   - 只依赖 EGL + GLES2/3 + Android NDK，不引入 GLX/GLFW 上游库。
 *   - 所有函数都不缓存 JNIEnv / 全局 JVM 状态，可被两个 JavaVM 同时调用。
 */
#ifndef CUBE_WINDOW_H
#define CUBE_WINDOW_H

#include <stddef.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef struct CubeWindow CubeWindow;

/* 事件类型：与 GLFW 语义一一对应，a/b/c 的含义见每个类型注释 */
enum {
    CUBE_EV_KEY = 1,           /* a=key b=action(0释放/1按下/2重复) c=mods   */
    CUBE_EV_CHAR = 2,          /* a=codepoint                                */
    CUBE_EV_MOUSE_BUTTON = 3,  /* a=button b=action(0释放/1按下) c=mods       */
    CUBE_EV_CURSOR_POS = 4,    /* x,y=窗口内坐标                             */
    CUBE_EV_SCROLL = 5,        /* x=横向偏移 y=纵向偏移                      */
    CUBE_EV_RESIZE = 6,        /* a=宽 b=高                                  */
    CUBE_EV_FOCUS = 7,         /* a=1 获得焦点 / 0 失去                      */
    CUBE_EV_CLOSE = 8          /* 请求关闭                                   */
};

typedef struct CubeEvent {
    int type;
    int a, b, c;
    double x, y;
} CubeEvent;

/* ---------- 生命周期 ---------- */

/** 初始化平台层（EGL display 等）。成功返回 0，失败返回负值并用 cube_window_last_error() 说明。 */
int cube_window_init(void);

/** 释放平台层全局资源（进程退出前调用；不强制要求）。 */
void cube_window_terminate(void);

/** 最近一次失败的原因（静态缓冲区，不归调用方释放）。 */
const char* cube_window_last_error(void);

/**
 * 从已经拿到的 ANativeWindow*（Android）建窗口。
 * 宽高传 0 表示跟随 surface 尺寸；成功后平台层接管该 ANativeWindow 的引用计数
 * （内部 ANativeWindow_acquire，destroy 时 release），调用方不需要再 release。
 * host 构建（CUBE_HOST_PBUFFER）下该函数返回 NULL。
 */
CubeWindow* cube_window_create_from_native_handle(void* anative_window, int width, int height);

/**
 * 离屏 pbuffer 窗口（host 冒烟测试用；Android 构建下也可用，走 EGL_PBUFFER_BIT）。
 * 用于「没有 Surface 也能验证 EGL/GLES 通路」的自检。
 */
CubeWindow* cube_window_create_pbuffer(int width, int height);

/** 纯窗口（不建上下文），host 上不需要；Android 上等价于 create_from_native_handle。 */
void cube_window_destroy(CubeWindow* w);

/** 把该窗口的 GL 上下文设为当前线程的当前上下文。 */
void cube_window_make_current(CubeWindow* w);

/** 交换缓冲（ANativeWindow 后端 = eglSwapBuffers）。 */
void cube_window_swap(CubeWindow* w);

/** 读回当前帧像素：RGBA8，返回 0 成功，负值失败。 */
int cube_window_read_pixels(CubeWindow* w, int x, int y, int width, int height,
                            unsigned char* out_rgba);

/* ---------- 状态查询 ---------- */

void cube_window_size(CubeWindow* w, int* width, int* height);
void cube_window_framebuffer_size(CubeWindow* w, int* width, int* height);
void cube_window_set_title(CubeWindow* w, const char* title);
void cube_window_set_visible(CubeWindow* w, int visible);

int  cube_window_should_close(CubeWindow* w);
void cube_window_set_should_close(CubeWindow* w, int value);

/** GL 函数解析：Android 上从 libgl4es.so 取（等价 glXGetProcAddress），host 上从 libGL/libGLESv2 取。 */
void* cube_window_get_proc(const char* name);

/** 单调时钟（秒，double），等价 glfwGetTime。 */
double cube_window_time(void);

/* ---------- 输入事件队列 ---------- */

/** 事件在窗口线程入队（可从任意线程调用，内部加锁）。 */
void cube_window_push_event(CubeWindow* w, const CubeEvent* event);

/** 取出一个事件，返回 1 表示有事件，0 表示队列空。 */
int cube_window_next_event(CubeWindow* w, CubeEvent* out);

void cube_window_get_cursor(CubeWindow* w, double* x, double* y);
void cube_window_set_cursor(CubeWindow* w, double x, double y);

/** 按键当前状态：返回 GLFW 的 action（0/1/2），未知键返回 -1。 */
int cube_window_get_key(CubeWindow* w, int key);
int cube_window_get_mouse_button(CubeWindow* w, int button);

/* ---------- 剪贴板 ---------- */

const char* cube_window_clipboard_get(void);
void cube_window_clipboard_set(const char* text);

/* ---------- 诊断信息 ---------- */

/** 把上下文信息（EGL 版本 / GLES 版本 / 渲染器）写成一行，供 App 自检界面展示。 */
const char* cube_window_context_info(CubeWindow* w);

#ifdef __cplusplus
}
#endif

#endif /* CUBE_WINDOW_H */
