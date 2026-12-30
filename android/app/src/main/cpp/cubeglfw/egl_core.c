/*
 * egl_core.c —— libcubeglfw 共享核心：
 *   EGL display / config / context 管理、事件队列、输入状态、剪贴板、
 *   时钟、proc 解析、诊断信息、错误与日志。
 *
 * 两个后端（host pbuffer / Android ANativeWindow）只负责建/销毁 surface，
 * 其余逻辑全部集中在本文件，避免两套实现漂移。
 *
 * 纯 C11，不依赖 GLFW / GLX / 任何 GPL 代码。
 */
#define _GNU_SOURCE

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <pthread.h>
#include <dlfcn.h>
#include <time.h>
#include <errno.h>

#include <EGL/egl.h>
#include <GLES2/gl2.h>

#include "cube_window.h"
#include "cube_internal.h"

/* ---------- 日志宏 ---------- */
#ifdef __ANDROID__
#include <android/log.h>
#define CUBE_LOGI(...) __android_log_print(ANDROID_LOG_INFO, "CubeGfx", __VA_ARGS__)
#else
#define CUBE_LOGI(...) fprintf(stderr, __VA_ARGS__)
#endif

/* ---------- 全局状态 ---------- */
static char g_last_error[1024] = "";
static pthread_mutex_t g_error_mutex = PTHREAD_MUTEX_INITIALIZER;

static EGLDisplay g_dpy = EGL_NO_DISPLAY;
static EGLConfig  g_config = (EGLConfig)0;
static int g_initialized = 0;

static void* g_gl4es_handle = NULL;  /* Android：优先从 libgl4es.so 取符号 */
static void* g_glesv2_handle = NULL; /* host：从 libGLESv2.so.2 取符号 */

static char g_clipboard[CUBE_CLIPBOARD_CAP] = "";
static pthread_mutex_t g_clipboard_mutex = PTHREAD_MUTEX_INITIALIZER;

/* ---------- 错误 ---------- */
static const char* egl_error_name(EGLint code)
{
    switch (code) {
    case EGL_SUCCESS:             return "EGL_SUCCESS";
    case EGL_NOT_INITIALIZED:     return "EGL_NOT_INITIALIZED";
    case EGL_BAD_ACCESS:          return "EGL_BAD_ACCESS";
    case EGL_BAD_ALLOC:           return "EGL_BAD_ALLOC";
    case EGL_BAD_ATTRIBUTE:       return "EGL_BAD_ATTRIBUTE";
    case EGL_BAD_CONFIG:          return "EGL_BAD_CONFIG";
    case EGL_BAD_CONTEXT:         return "EGL_BAD_CONTEXT";
    case EGL_BAD_CURRENT_SURFACE: return "EGL_BAD_CURRENT_SURFACE";
    case EGL_BAD_DISPLAY:         return "EGL_BAD_DISPLAY";
    case EGL_BAD_MATCH:           return "EGL_BAD_MATCH";
    case EGL_BAD_NATIVE_PIXMAP:   return "EGL_BAD_NATIVE_PIXMAP";
    case EGL_BAD_NATIVE_WINDOW:   return "EGL_BAD_NATIVE_WINDOW";
    case EGL_BAD_PARAMETER:       return "EGL_BAD_PARAMETER";
    case EGL_BAD_SURFACE:         return "EGL_BAD_SURFACE";
    case EGL_CONTEXT_LOST:         return "EGL_CONTEXT_LOST";
    default:                      return "EGL_UNKNOWN";
    }
}

void cube_internal_set_error(const char* step, const char* detail)
{
    EGLint code = eglGetError();
    pthread_mutex_lock(&g_error_mutex);
    snprintf(g_last_error, sizeof(g_last_error), "[%s] %s (egl=0x%x %s, errno=%d)",
             step ? step : "?",
             detail ? detail : "?",
             (unsigned)code, egl_error_name(code), errno);
    pthread_mutex_unlock(&g_error_mutex);
    CUBE_LOGI("cubeglfw error: %s\n", g_last_error);
}

const char* cube_window_last_error(void)
{
    pthread_mutex_lock(&g_error_mutex);
    const char* out = g_last_error;
    pthread_mutex_unlock(&g_error_mutex);
    return out;
}

/* ---------- EGL config 选择 ---------- */
EGLConfig cube_internal_choose_config(EGLDisplay dpy)
{
    /* 尝试顺序（任务约定）：
     *  1) GLES2 + PBUFFER|WINDOW，深度 24
     *  2) GLES2 + PBUFFER|WINDOW，无深度
     *  3) GLES2 + PBUFFER，深度 24
     *  4) GLES2 + PBUFFER，无深度
     */
    const EGLint renderable = EGL_OPENGL_ES2_BIT;
    EGLint surfaces[2] = { EGL_PBUFFER_BIT | EGL_WINDOW_BIT, EGL_PBUFFER_BIT };
    int depth_on[2] = { EGL_TRUE, EGL_FALSE };

    for (int s = 0; s < 2; ++s) {
        for (int d = 0; d < 2; ++d) {
            EGLint attrs[16];
            int n = 0;
            attrs[n++] = EGL_RENDERABLE_TYPE; attrs[n++] = renderable;
            attrs[n++] = EGL_SURFACE_TYPE;    attrs[n++] = surfaces[s];
            attrs[n++] = EGL_RED_SIZE;   attrs[n++] = 8;
            attrs[n++] = EGL_GREEN_SIZE; attrs[n++] = 8;
            attrs[n++] = EGL_BLUE_SIZE;  attrs[n++] = 8;
            attrs[n++] = EGL_ALPHA_SIZE; attrs[n++] = 8;
            if (depth_on[d]) { attrs[n++] = EGL_DEPTH_SIZE; attrs[n++] = 24; }
            attrs[n++] = EGL_NONE;

            EGLConfig cfgs[16];
            EGLint num = 0;
            if (eglChooseConfig(dpy, attrs, cfgs, 16, &num) && num > 0) {
                return cfgs[0];
            }
        }
    }
    return (EGLConfig)0;
}

EGLContext cube_internal_create_context(EGLDisplay dpy, EGLConfig cfg)
{
    /* 优先 GLES3，失败退 GLES2。 */
    const EGLint attr3[] = { EGL_CONTEXT_CLIENT_VERSION, 3, EGL_NONE };
    EGLContext ctx = eglCreateContext(dpy, cfg, EGL_NO_CONTEXT, attr3);
    if (ctx != EGL_NO_CONTEXT) {
        return ctx;
    }
    const EGLint attr2[] = { EGL_CONTEXT_CLIENT_VERSION, 2, EGL_NONE };
    ctx = eglCreateContext(dpy, cfg, EGL_NO_CONTEXT, attr2);
    return ctx;
}

/* ---------- 生命周期 ---------- */
int cube_window_init(void)
{
    if (g_initialized) {
        return 0;
    }

    EGLint major = 0, minor = 0;
    /* 部分软件 EGL 实现（Mesa + Xvfb）在 display 刚起来时首次 eglInitialize
     * 可能握手未就绪；做有限次重试，避免把瞬时握手失败当成硬失败。 */
    for (int attempt = 0; attempt < 5; ++attempt) {
        g_dpy = eglGetDisplay(EGL_DEFAULT_DISPLAY);
        if (g_dpy == EGL_NO_DISPLAY) {
            cube_internal_set_error("eglGetDisplay", "failed to get default display");
            return -1;
        }
        if (eglInitialize(g_dpy, &major, &minor)) {
            break;
        }
        eglTerminate(g_dpy);
        g_dpy = EGL_NO_DISPLAY;
        if (attempt < 4) {
            struct timespec ts = { 0, 100 * 1000 * 1000 };
            nanosleep(&ts, NULL);
        }
    }
    if (g_dpy == EGL_NO_DISPLAY) {
        cube_internal_set_error("eglInitialize", "failed to initialize display after retries");
        return -2;
    }

    g_config = cube_internal_choose_config(g_dpy);
    if (g_config == (EGLConfig)0) {
        cube_internal_set_error("eglChooseConfig", "no matching EGL config");
        eglTerminate(g_dpy);
        g_dpy = EGL_NO_DISPLAY;
        return -3;
    }

    g_initialized = 1;
    CUBE_LOGI("cubeglfw initialized: EGL %d.%d\n", (int)major, (int)minor);
    return 0;
}

void cube_window_terminate(void)
{
    if (g_gl4es_handle) { dlclose(g_gl4es_handle); g_gl4es_handle = NULL; }
    if (g_glesv2_handle) { dlclose(g_glesv2_handle); g_glesv2_handle = NULL; }
    if (g_dpy != EGL_NO_DISPLAY) {
        eglMakeCurrent(g_dpy, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
        eglTerminate(g_dpy);
        g_dpy = EGL_NO_DISPLAY;
    }
    g_config = (EGLConfig)0;
    g_initialized = 0;
}

static CubeWindow* window_alloc(void)
{
    CubeWindow* w = (CubeWindow*)calloc(1, sizeof(CubeWindow));
    if (!w) {
        cube_internal_set_error("calloc", "out of memory");
        return NULL;
    }
    pthread_mutex_init(&w->ev_mutex, NULL);
    w->dpy = g_dpy;
    w->cfg = g_config;
    w->ctx = EGL_NO_CONTEXT;
    w->surf = EGL_NO_SURFACE;
    return w;
}

/* 后端建 surface 成功后，公共收尾：建上下文已由后端前的公共路径处理？
 * 这里统一：backend 先建 surface，再建 context。 */
CubeWindow* cube_internal_begin(int width, int height, void* native_window)
{
    if (!g_initialized) {
        if (cube_window_init() != 0) {
            return NULL;
        }
    }
    CubeWindow* w = window_alloc();
    if (!w) {
        return NULL;
    }
    w->width = width;
    w->height = height;
    w->native_window = native_window;

    if (!cube_backend_create_surface(w)) {
        cube_internal_set_error("backend_create_surface", "surface creation failed");
        pthread_mutex_destroy(&w->ev_mutex);
        free(w);
        return NULL;
    }

    w->ctx = cube_internal_create_context(w->dpy, w->cfg);
    if (w->ctx == EGL_NO_CONTEXT) {
        cube_internal_set_error("eglCreateContext", "GLES3/GLES2 context both failed");
        eglDestroySurface(w->dpy, w->surf);
        cube_backend_release(w);
        pthread_mutex_destroy(&w->ev_mutex);
        free(w);
        return NULL;
    }
    return w;
}

CubeWindow* cube_window_create_pbuffer(int width, int height)
{
    if (width <= 0 || height <= 0) {
        cube_internal_set_error("create_pbuffer", "invalid pbuffer size");
        return NULL;
    }
    return cube_internal_begin(width, height, NULL);
}

void cube_window_destroy(CubeWindow* w)
{
    if (!w) return;
    if (w->surf != EGL_NO_SURFACE) {
        eglDestroySurface(w->dpy, w->surf);
        w->surf = EGL_NO_SURFACE;
    }
    if (w->ctx != EGL_NO_CONTEXT) {
        eglDestroyContext(w->dpy, w->ctx);
        w->ctx = EGL_NO_CONTEXT;
    }
    cube_backend_release(w);
    pthread_mutex_destroy(&w->ev_mutex);
    free(w);
}

void cube_window_make_current(CubeWindow* w)
{
    if (!w) return;
    if (!eglMakeCurrent(w->dpy, w->surf, w->surf, w->ctx)) {
        cube_internal_set_error("eglMakeCurrent", "make current failed");
    }
}

void cube_window_swap(CubeWindow* w)
{
    if (!w) return;
    if (!eglSwapBuffers(w->dpy, w->surf)) {
        cube_internal_set_error("eglSwapBuffers", "swap failed");
    }
}

int cube_window_read_pixels(CubeWindow* w, int x, int y, int width, int height,
                             unsigned char* out_rgba)
{
    if (!w || !out_rgba || width <= 0 || height <= 0) {
        cube_internal_set_error("read_pixels", "bad arguments");
        return -1;
    }
    /* GLES2 的 glReadPixels 只接受 GL_RGBA / GL_UNSIGNED_BYTE。 */
    glReadPixels(x, y, width, height, GL_RGBA, GL_UNSIGNED_BYTE, out_rgba);
    GLenum err = glGetError();
    if (err != GL_NO_ERROR) {
        cube_internal_set_error("glReadPixels", "GL error during readback");
        return -2;
    }
    return 0;
}

/* ---------- 状态查询 ---------- */
void cube_window_size(CubeWindow* w, int* width, int* height)
{
    if (!w) return;
    if (width)  *width = w->width;
    if (height) *height = w->height;
}

void cube_window_framebuffer_size(CubeWindow* w, int* width, int* height)
{
    if (!w) return;
    if (width)  *width = w->fb_width;
    if (height) *height = w->fb_height;
}

void cube_window_set_title(CubeWindow* w, const char* title)
{
    (void)w; (void)title; /* 平台层不管理窗口标题 */
}

void cube_window_set_visible(CubeWindow* w, int visible)
{
    (void)w; (void)visible; /* 可见性由 App/Surface 生命周期管理 */
}

int cube_window_should_close(CubeWindow* w)
{
    return w ? w->should_close : 0;
}

void cube_window_set_should_close(CubeWindow* w, int value)
{
    if (w) w->should_close = value ? 1 : 0;
}

/* ---------- GL 符号解析 ---------- */
void* cube_window_get_proc(const char* name)
{
    if (!name || !*name) return NULL;

#ifdef __ANDROID__
    if (!g_gl4es_handle) {
        g_gl4es_handle = dlopen("libgl4es.so", RTLD_LAZY | RTLD_LOCAL);
    }
    if (g_gl4es_handle) {
        void* p = dlsym(g_gl4es_handle, name);
        if (p) return p;
    }
#else
    if (!g_glesv2_handle) {
        g_glesv2_handle = dlopen("libGLESv2.so.2", RTLD_LAZY | RTLD_LOCAL);
    }
    if (g_glesv2_handle) {
        void* p = dlsym(g_glesv2_handle, name);
        if (p) return p;
    }
#endif

    /* 兜底：EGL 标准 proc 地址。 */
    return eglGetProcAddress(name);
}

/* ---------- 单调时钟 ---------- */
double cube_window_time(void)
{
    struct timespec ts;
    if (clock_gettime(CLOCK_MONOTONIC, &ts) != 0) {
        return 0.0;
    }
    return (double)ts.tv_sec + (double)ts.tv_nsec / 1e9;
}

/* ---------- 事件队列 ---------- */
void cube_window_push_event(CubeWindow* w, const CubeEvent* event)
{
    if (!w || !event) return;
    pthread_mutex_lock(&w->ev_mutex);

    if (w->ev_count == CUBE_EVENT_CAPACITY) {
        /* 队列满：丢最旧一条，避免阻塞输入线程。 */
        w->ev_head = (w->ev_head + 1) % CUBE_EVENT_CAPACITY;
        w->ev_count--;
    }
    w->events[w->ev_tail] = *event;
    w->ev_tail = (w->ev_tail + 1) % CUBE_EVENT_CAPACITY;
    w->ev_count++;

    /* 同步内部输入状态 */
    if (event->type == CUBE_EV_KEY) {
        if (event->a >= 0 && event->a <= CUBE_KEY_MAX) {
            w->keys[event->a] = event->b;
        }
    } else if (event->type == CUBE_EV_MOUSE_BUTTON) {
        if (event->a >= 0 && event->a < CUBE_BUTTON_MAX) {
            w->buttons[event->a] = event->b;
        }
    } else if (event->type == CUBE_EV_CURSOR_POS) {
        w->cursor_x = event->x;
        w->cursor_y = event->y;
    } else if (event->type == CUBE_EV_CLOSE) {
        w->should_close = 1;
    }

    pthread_mutex_unlock(&w->ev_mutex);
}

int cube_window_next_event(CubeWindow* w, CubeEvent* out)
{
    if (!w || !out) return 0;
    pthread_mutex_lock(&w->ev_mutex);
    if (w->ev_count == 0) {
        pthread_mutex_unlock(&w->ev_mutex);
        return 0;
    }
    *out = w->events[w->ev_head];
    w->ev_head = (w->ev_head + 1) % CUBE_EVENT_CAPACITY;
    w->ev_count--;
    pthread_mutex_unlock(&w->ev_mutex);
    return 1;
}

void cube_window_get_cursor(CubeWindow* w, double* x, double* y)
{
    if (!w) return;
    pthread_mutex_lock(&w->ev_mutex);
    if (x) *x = w->cursor_x;
    if (y) *y = w->cursor_y;
    pthread_mutex_unlock(&w->ev_mutex);
}

void cube_window_set_cursor(CubeWindow* w, double x, double y)
{
    if (!w) return;
    pthread_mutex_lock(&w->ev_mutex);
    w->cursor_x = x;
    w->cursor_y = y;
    pthread_mutex_unlock(&w->ev_mutex);

    CubeEvent ev;
    memset(&ev, 0, sizeof(ev));
    ev.type = CUBE_EV_CURSOR_POS;
    ev.x = x;
    ev.y = y;
    cube_window_push_event(w, &ev);
}

int cube_window_get_key(CubeWindow* w, int key)
{
    if (!w) return -1;
    if (key < 0 || key > CUBE_KEY_MAX) return -1;
    pthread_mutex_lock(&w->ev_mutex);
    int action = w->keys[key];
    pthread_mutex_unlock(&w->ev_mutex);
    return action;
}

int cube_window_get_mouse_button(CubeWindow* w, int button)
{
    if (!w) return -1;
    if (button < 0 || button >= CUBE_BUTTON_MAX) return -1;
    pthread_mutex_lock(&w->ev_mutex);
    int action = w->buttons[button];
    pthread_mutex_unlock(&w->ev_mutex);
    return action;
}

/* ---------- 剪贴板（进程内静态缓冲） ---------- */
const char* cube_window_clipboard_get(void)
{
    pthread_mutex_lock(&g_clipboard_mutex);
    const char* out = g_clipboard;
    pthread_mutex_unlock(&g_clipboard_mutex);
    return out;
}

void cube_window_clipboard_set(const char* text)
{
    pthread_mutex_lock(&g_clipboard_mutex);
    if (!text) {
        g_clipboard[0] = '\0';
    } else {
        snprintf(g_clipboard, sizeof(g_clipboard), "%s", text);
    }
    pthread_mutex_unlock(&g_clipboard_mutex);
}

/* ---------- 诊断信息 ---------- */
const char* cube_window_context_info(CubeWindow* w)
{
    static char buf[1024];
    if (!w) {
        snprintf(buf, sizeof(buf), "(no context)");
        return buf;
    }
    const char* egl_ver   = eglQueryString(w->dpy, EGL_VERSION);
    const char* gl_ver    = (const char*)glGetString(GL_VERSION);
    const char* gl_render = (const char*)glGetString(GL_RENDERER);

    /* GL_VERSION 形如 "OpenGL ES 3.2 Mesa ..."，去掉前缀只留版本串。 */
    const char* gl_ver_short = gl_ver;
    if (gl_ver && strncmp(gl_ver, "OpenGL ES ", 10) == 0) {
        gl_ver_short = gl_ver + 10;
    }

    snprintf(buf, sizeof(buf), "EGL %s / GLES %s / %s",
             egl_ver      ? egl_ver      : "?",
             gl_ver_short ? gl_ver_short : "?",
             gl_render    ? gl_render    : "?");
    return buf;
}
