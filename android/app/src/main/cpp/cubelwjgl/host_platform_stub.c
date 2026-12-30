/*
 * host_platform_stub.c — 仅 Linux host 冒烟测试用的平台层参考实现。
 *
 * 说明：正式平台层 libcubeglfw.so 由另一开发人员按 cube_window.h 契约交付
 * （Android ANativeWindow 后端）。本文件只是为了在没有真机 / 没有 cubeglfw
 * 产物时，于本机 Mesa EGL + GLES2 上把「起 pbuffer 上下文 → 清屏 → 着色器
 * 三角形 → glReadPixels」整条链路跑通；Android NDK 构建不编译本文件。
 *
 * 实现严格遵循 cube_window.h 的 C ABI；符号名与正式 cubeglfw 保持一致，
 * 便于胶水层无差别 dlopen。
 */
#define _GNU_SOURCE
#include <EGL/egl.h>
#include <GLES2/gl2.h>
#include <dlfcn.h>
#include <pthread.h>
#include <string.h>
#include <stdio.h>
#include <stdlib.h>
#include <stdint.h>
#include <time.h>
#include "cube_window.h"

#ifndef EGL_OPENGL_ES2_BIT
#define EGL_OPENGL_ES2_BIT 0x0004
#endif

typedef struct CubeWindow {
    EGLSurface surface;
    EGLContext context;
    int width;
    int height;
    int should_close;
    double cursor_x;
    double cursor_y;
} CubeWindow;

static EGLDisplay g_dpy = EGL_NO_DISPLAY;
static EGLConfig g_config = 0;
static int g_inited = 0;
static char g_last_err[512] = {0};
static char g_clipboard[1024] = {0};

/* 事件环形队列。 */
#define EV_CAP 256
static CubeEvent g_events[EV_CAP];
static int g_ev_head = 0, g_ev_tail = 0, g_ev_count = 0;
static pthread_mutex_t g_ev_lock = PTHREAD_MUTEX_INITIALIZER;

static void set_err(const char *msg) {
    strncpy(g_last_err, msg, sizeof(g_last_err) - 1);
    g_last_err[sizeof(g_last_err) - 1] = '\0';
}

static double now_seconds(void) {
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (double)ts.tv_sec + (double)ts.tv_nsec * 1e-9;
}

int cube_window_init(void) {
    if (g_inited) return 0;
    g_dpy = eglGetDisplay(EGL_DEFAULT_DISPLAY);
    if (g_dpy == EGL_NO_DISPLAY) { set_err("eglGetDisplay failed"); return -1; }

    EGLint major = 0, minor = 0;
    if (!eglInitialize(g_dpy, &major, &minor)) { set_err("eglInitialize failed"); return -1; }

    const EGLint attribs[] = {
        EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT,
        EGL_SURFACE_TYPE, EGL_PBUFFER_BIT,
        EGL_RED_SIZE, 8,
        EGL_GREEN_SIZE, 8,
        EGL_BLUE_SIZE, 8,
        EGL_ALPHA_SIZE, 8,
        EGL_DEPTH_SIZE, 16,
        EGL_STENCIL_SIZE, 0,
        EGL_NONE
    };
    EGLint num = 0;
    if (!eglChooseConfig(g_dpy, attribs, &g_config, 1, &num) || num == 0) {
        set_err("eglChooseConfig failed");
        return -1;
    }
    g_inited = 1;
    return 0;
}

void cube_window_terminate(void) {
    if (g_dpy != EGL_NO_DISPLAY) {
        eglMakeCurrent(g_dpy, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
        eglTerminate(g_dpy);
        g_dpy = EGL_NO_DISPLAY;
    }
    g_inited = 0;
}

const char *cube_window_last_error(void) {
    return g_last_err;
}

CubeWindow *cube_window_create_from_native_handle(void *anative_window, int width, int height) {
    (void)anative_window; (void)width; (void)height;
    set_err("host stub: create_from_native_handle unavailable (use create_pbuffer)");
    return NULL;
}

CubeWindow *cube_window_create_pbuffer(int width, int height) {
    if (!g_inited) { set_err("platform not initialized"); return NULL; }
    if (width <= 0) width = 320;
    if (height <= 0) height = 240;

    CubeWindow *w = (CubeWindow *)calloc(1, sizeof(CubeWindow));
    if (!w) { set_err("out of memory"); return NULL; }
    w->width = width;
    w->height = height;

    const EGLint surf_attr[] = {
        EGL_WIDTH, width,
        EGL_HEIGHT, height,
        EGL_NONE
    };
    w->surface = eglCreatePbufferSurface(g_dpy, g_config, surf_attr);
    if (w->surface == EGL_NO_SURFACE) { set_err("eglCreatePbufferSurface failed"); free(w); return NULL; }

    const EGLint ctx_attr[] = {
        EGL_CONTEXT_CLIENT_VERSION, 2,
        EGL_NONE
    };
    w->context = eglCreateContext(g_dpy, g_config, EGL_NO_CONTEXT, ctx_attr);
    if (w->context == EGL_NO_CONTEXT) { set_err("eglCreateContext failed"); eglDestroySurface(g_dpy, w->surface); free(w); return NULL; }

    if (!eglMakeCurrent(g_dpy, w->surface, w->surface, w->context)) {
        set_err("eglMakeCurrent failed");
        eglDestroyContext(g_dpy, w->context);
        eglDestroySurface(g_dpy, w->surface);
        free(w);
        return NULL;
    }
    return w;
}

void cube_window_destroy(struct CubeWindow *window) {
    if (!window) return;
    CubeWindow *w = (CubeWindow *)window;
    if (g_dpy != EGL_NO_DISPLAY) {
        eglDestroyContext(g_dpy, w->context);
        eglDestroySurface(g_dpy, w->surface);
    }
    free(w);
}

void cube_window_make_current(struct CubeWindow *window) {
    CubeWindow *w = (CubeWindow *)window;
    if (!w) return;
    eglMakeCurrent(g_dpy, w->surface, w->surface, w->context);
}

void cube_window_swap(struct CubeWindow *window) {
    CubeWindow *w = (CubeWindow *)window;
    if (w) eglSwapBuffers(g_dpy, w->surface);
}

int cube_window_read_pixels(struct CubeWindow *window, int x, int y, int width, int height, unsigned char *out_rgba) {
    (void)window;
    if (!out_rgba) return -1;
    glReadPixels(x, y, width, height, GL_RGBA, GL_UNSIGNED_BYTE, out_rgba);
    return glGetError() == GL_NO_ERROR ? 0 : -1;
}

void cube_window_size(struct CubeWindow *window, int *width, int *height) {
    CubeWindow *w = (CubeWindow *)window;
    if (width) *width = w ? w->width : 0;
    if (height) *height = w ? w->height : 0;
}

void cube_window_framebuffer_size(struct CubeWindow *window, int *width, int *height) {
    cube_window_size(window, width, height);
}

void cube_window_set_title(struct CubeWindow *window, const char *title) {
    (void)window; (void)title;
}

void cube_window_set_visible(struct CubeWindow *window, int visible) {
    (void)window; (void)visible;
}

int cube_window_should_close(struct CubeWindow *window) {
    CubeWindow *w = (CubeWindow *)window;
    return w ? w->should_close : 0;
}

void cube_window_set_should_close(struct CubeWindow *window, int value) {
    CubeWindow *w = (CubeWindow *)window;
    if (w) w->should_close = value;
}

void *cube_window_get_proc(const char *name) {
    if (!name) return NULL;
    void *p = eglGetProcAddress(name);
    if (!p) p = dlsym(RTLD_DEFAULT, name);
    return p;
}

double cube_window_time(void) {
    return now_seconds();
}

void cube_window_push_event(struct CubeWindow *window, const CubeEvent *event) {
    (void)window;
    const CubeEvent *ev = (const CubeEvent *)event;
    pthread_mutex_lock(&g_ev_lock);
    if (g_ev_count < EV_CAP) {
        g_events[g_ev_tail].type = ev->type;
        g_events[g_ev_tail].a = ev->a;
        g_events[g_ev_tail].b = ev->b;
        g_events[g_ev_tail].c = ev->c;
        g_events[g_ev_tail].x = ev->x;
        g_events[g_ev_tail].y = ev->y;
        g_ev_tail = (g_ev_tail + 1) % EV_CAP;
        g_ev_count++;
    }
    pthread_mutex_unlock(&g_ev_lock);
}

int cube_window_next_event(struct CubeWindow *window, CubeEvent *out) {
    (void)window;
    CubeEvent *dst = (CubeEvent *)out;
    pthread_mutex_lock(&g_ev_lock);
    if (g_ev_count == 0) { pthread_mutex_unlock(&g_ev_lock); return 0; }
    const CubeEvent *src = &g_events[g_ev_head];
    dst->type = src->type; dst->a = src->a; dst->b = src->b; dst->c = src->c;
    dst->x = src->x; dst->y = src->y;
    g_ev_head = (g_ev_head + 1) % EV_CAP;
    g_ev_count--;
    pthread_mutex_unlock(&g_ev_lock);
    return 1;
}

void cube_window_get_cursor(struct CubeWindow *window, double *x, double *y) {
    CubeWindow *w = (CubeWindow *)window;
    if (x) *x = w ? w->cursor_x : 0;
    if (y) *y = w ? w->cursor_y : 0;
}

void cube_window_set_cursor(struct CubeWindow *window, double x, double y) {
    CubeWindow *w = (CubeWindow *)window;
    if (w) { w->cursor_x = x; w->cursor_y = y; }
}

int cube_window_get_key(struct CubeWindow *window, int key) {
    (void)window; (void)key;
    return -1;
}

int cube_window_get_mouse_button(struct CubeWindow *window, int button) {
    (void)window; (void)button;
    return -1;
}

const char *cube_window_clipboard_get(void) {
    return g_clipboard;
}

void cube_window_clipboard_set(const char *text) {
    strncpy(g_clipboard, text ? text : "", sizeof(g_clipboard) - 1);
    g_clipboard[sizeof(g_clipboard) - 1] = '\0';
}

const char *cube_window_context_info(struct CubeWindow *window) {
    (void)window;
    static char info[512];
    const char *version = (const char *)glGetString(GL_VERSION);
    const char *renderer = (const char *)glGetString(GL_RENDERER);
    const char *vendor = (const char *)glGetString(GL_VENDOR);
    snprintf(info, sizeof(info), "EGL %d.%d / %s / renderer=%s / vendor=%s",
             1, 4, version ? version : "?", renderer ? renderer : "?", vendor ? vendor : "?");
    return info;
}
