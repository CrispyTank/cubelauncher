/*
 * cube_window_host.c —— host（Linux）后端：
 *   surface 一律用 eglCreatePbufferSurface，不依赖 X 窗口；
 *   xvfb-run 下由 Mesa llvmpipe 软件渲染跑通整条 EGL/GLES 链路。
 *
 * 本文件仅提供后端钩子；公共 EGL/上下文/输入逻辑在 egl_core.c。
 */
#define _GNU_SOURCE

#include <stdlib.h>

#include <EGL/egl.h>

#include "cube_window.h"
#include "cube_internal.h"

EGLBoolean cube_backend_create_surface(CubeWindow* w)
{
    if (!w) return EGL_FALSE;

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
    w->native_window = NULL;
}

/* host 上没有原生窗口句柄，按契约返回 NULL。 */
CubeWindow* cube_window_create_from_native_handle(void* anative_window, int width, int height)
{
    (void)anative_window; (void)width; (void)height;
    return NULL;
}
