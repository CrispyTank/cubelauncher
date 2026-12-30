/*
 * cube_dispatch.h — 平台层（libcubeglfw.so）函数指针表。
 *
 * 胶水层运行期 dlopen 平台库，dlsym 本表全部符号；绝不静态链接 cubeglfw。
 * 事件结构镜像 cube_window.h（CUBE_EV_*），保持 ABI 一致。
 */
#ifndef CUBE_LWJGL_DISPATCH_H
#define CUBE_LWJGL_DISPATCH_H

#include <stddef.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef struct CubeLWJGLEvent {
    int type;
    int a, b, c;
    double x, y;
} CubeLWJGLEvent;

enum {
    CUBE_LWJGL_EV_KEY = 1,
    CUBE_LWJGL_EV_CHAR = 2,
    CUBE_LWJGL_EV_MOUSE_BUTTON = 3,
    CUBE_LWJGL_EV_CURSOR_POS = 4,
    CUBE_LWJGL_EV_SCROLL = 5,
    CUBE_LWJGL_EV_RESIZE = 6,
    CUBE_LWJGL_EV_FOCUS = 7,
    CUBE_LWJGL_EV_CLOSE = 8
};

typedef struct CubeDispatch {
    void *handle;

    int   (*init)(void);
    void  (*terminate)(void);
    const char *(*last_error)(void);
    void *(*create_from_native_handle)(void *, int, int);
    void *(*create_pbuffer)(int, int);
    void  (*destroy)(void *);
    void  (*make_current)(void *);
    void  (*swap)(void *);
    int   (*read_pixels)(void *, int, int, int, int, unsigned char *);
    void  (*size)(void *, int *, int *);
    void  (*framebuffer_size)(void *, int *, int *);
    void  (*set_title)(void *, const char *);
    void  (*set_visible)(void *, int);
    int   (*should_close)(void *);
    void  (*set_should_close)(void *, int);
    void *(*get_proc)(const char *);
    double (*time)(void);
    void  (*push_event)(void *, const CubeLWJGLEvent *);
    int   (*next_event)(void *, CubeLWJGLEvent *);
    void  (*get_cursor)(void *, double *, double *);
    void  (*set_cursor)(void *, double, double);
    int   (*get_key)(void *, int);
    int   (*get_mouse_button)(void *, int);
    const char *(*clipboard_get)(void);
    void  (*clipboard_set)(const char *);
    const char *(*context_info)(void *);
} CubeDispatch;

/* 全局函数表（懒加载，见 cubelwjgl.c）。 */
extern CubeDispatch g_cube;

/* 确保平台层已加载；失败返回非零并填充 err_msg（容量 1024）。 */
int cube_dispatch_ensure(char *err_msg, size_t err_size);

/* GL 符号惰性解析 + 缓存；找不到返回 NULL（调用方抛 UnsatisfiedLinkError）。 */
void *cube_gl_resolve(const char *name);

#ifdef __cplusplus
}
#endif

#endif /* CUBE_LWJGL_DISPATCH_H */
