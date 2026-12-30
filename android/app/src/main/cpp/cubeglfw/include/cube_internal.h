/*
 * cube_internal.h —— libcubeglfw 内部共享定义（不对外导出）
 *
 * 公共 ABI 以 cube_window.h 为准；本头文件只被本目录内的 .c 包含。
 */
#ifndef CUBE_INTERNAL_H
#define CUBE_INTERNAL_H

#include <pthread.h>
#include <EGL/egl.h>

#include "cube_window.h"

#define CUBE_EVENT_CAPACITY 64
#define CUBE_KEY_MAX 348 /* GLFW_KEY_LAST */
#define CUBE_BUTTON_MAX 8
#define CUBE_CLIPBOARD_CAP 4096

struct CubeWindow {
    EGLDisplay  dpy;
    EGLContext  ctx;
    EGLSurface  surf;
    EGLConfig   cfg;

    int width;
    int height;
    int fb_width;
    int fb_height;

    int should_close;

    double cursor_x;
    double cursor_y;

    int keys[CUBE_KEY_MAX + 1];
    int buttons[CUBE_BUTTON_MAX];

    pthread_mutex_t ev_mutex;
    CubeEvent events[CUBE_EVENT_CAPACITY];
    int ev_head;
    int ev_tail;
    int ev_count;

    /* Android 后端持有；host 后端置 NULL */
    void* native_window;
};

/* ---------- 全局错误缓冲 ---------- */
void cube_internal_set_error(const char* step, const char* detail);

/* ---------- 共享 EGL 辅助 ---------- */
EGLConfig cube_internal_choose_config(EGLDisplay dpy);
EGLContext cube_internal_create_context(EGLDisplay dpy, EGLConfig cfg);
CubeWindow* cube_internal_begin(int width, int height, void* native_window);

/* ---------- 后端钩子（由 host/android 两个实现提供） ---------- */
/* 用后端特定方式创建 surface；成功返回 EGL_TRUE 并填 surf/尺寸。 */
EGLBoolean cube_backend_create_surface(CubeWindow* w);
/* 后端特定清理（ANativeWindow_release 等）。 */
void cube_backend_release(CubeWindow* w);

#endif /* CUBE_INTERNAL_H */
