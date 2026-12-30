/*
 * cube_window_android.c —— Android 后端：
 *   从 ANativeWindow* 建 EGL window surface；无原生句柄时退化为 pbuffer。
 *
 * 引用计数：create 时 ANativeWindow_acquire，destroy 时 ANativeWindow_release，
 * 调用方无需再 release。
 */
#define _GNU_SOURCE

#include <stdlib.h>

#include <EGL/egl.h>
#include <android/native_window.h>

#include "cube_window.h"
#include "cube_internal.h"

EGLBoolean cube_backend_create_surface(CubeWindow* w)
{
    if (!w) return EGL_FALSE;

    if (w->native_window != NULL) {
        ANativeWindow* win = (ANativeWindow*)w->native_window;
        w->surf = eglCreateWindowSurface(w->dpy, w->cfg,
                                         (EGLNativeWindowType)win, NULL);
        if (w->surf == EGL_NO_SURFACE) {
            return EGL_FALSE;
        }
        w->fb_width  = w->width;
        w->fb_height = w->height;
        return EGL_TRUE;
    }

    /* 无原生句柄：退化为 pbuffer（自检路径）。 */
    EGLint attrs[] = {
        EGL_WIDTH,  w->width,
        EGL_HEIGHT, w->height,
        EGL_NONE
    };
    w->surf = eglCreatePbufferSurface(w->dpy, w->cfg, attrs);
    if (w->surf == EGL_NO_SURFACE) {
        return EGL_FALSE;
    }
    w->fb_width  = w->width;
    w->fb_height = w->height;
    return EGL_TRUE;
}

void cube_backend_release(CubeWindow* w)
{
    if (!w) return;
    if (w->native_window != NULL) {
        ANativeWindow_release((ANativeWindow*)w->native_window);
        w->native_window = NULL;
    }
}

CubeWindow* cube_window_create_from_native_handle(void* anative_window, int width, int height)
{
    if (!anative_window) {
        cube_internal_set_error("create_from_native_handle", "null ANativeWindow");
        return NULL;
    }
    ANativeWindow* win = (ANativeWindow*)anative_window;
    ANativeWindow_acquire(win);

    if (width <= 0 || height <= 0) {
        width  = ANativeWindow_getWidth(win);
        height = ANativeWindow_getHeight(win);
    }
    if (width <= 0 || height <= 0) {
        ANativeWindow_release(win);
        cube_internal_set_error("ANativeWindow_getSize", "invalid surface size");
        return NULL;
    }

    CubeWindow* w = cube_internal_begin(width, height, win);
    if (!w) {
        ANativeWindow_release(win);
        return NULL;
    }
    return w;
}
