/*
 * cubelwjgl.c — CubeLauncher 自研 LWJGL3 JNI 胶水层（libcubelwjgl.so）
 *
 * 职责：
 *   - 运行期 dlopen("libcubeglfw.so")（平台层窗口/EGL/输入），dlsym 到函数表；
 *   - GL 符号一律经平台层 cube_window_get_proc 惰性解析 + 缓存，解析失败抛
 *     UnsatisfiedLinkError 并在消息里写清函数名；
 *   - 把 org.lwjgl.* 的 nXxx native 方法转成对平台层 / GL 的调用。
 *
 * 设计约束：
 *   - 不静态链接 libcubeglfw / libGL4ES；
 *   - 不缓存 JNIEnv 到全局；事件派发按需取 env；
 *   - JNI_OnLoad 只做静态初始化，首次调用时才懒加载平台层。
 *
 * 本文件为 CubeLauncher 自研实现，未使用任何 PojavLauncher / PojavLib 代码。
 */
#define _GNU_SOURCE
#include <jni.h>
#include <dlfcn.h>
#include <pthread.h>
#include <string.h>
#include <stdio.h>
#include <stdlib.h>
#include <stdint.h>
#include <stdarg.h>
#include "cube_dispatch.h"

CubeDispatch g_cube;

/* ------------------------------------------------------------------ */
/* 平台层懒加载                                                        */
/* ------------------------------------------------------------------ */

static pthread_once_t g_once = PTHREAD_ONCE_INIT;
static char g_load_err[1024] = {0};
static int g_loaded = 0;

typedef struct { const char *sym; size_t off; } SymEntry;

#define SYM(f) { "cube_window_" #f, offsetof(CubeDispatch, f) }

static const SymEntry k_symbols[] = {
    SYM(init),
    SYM(terminate),
    SYM(last_error),
    SYM(create_from_native_handle),
    SYM(create_pbuffer),
    SYM(destroy),
    SYM(make_current),
    SYM(swap),
    SYM(read_pixels),
    SYM(size),
    SYM(framebuffer_size),
    SYM(set_title),
    SYM(set_visible),
    SYM(should_close),
    SYM(set_should_close),
    SYM(get_proc),
    SYM(time),
    SYM(push_event),
    SYM(next_event),
    SYM(get_cursor),
    SYM(set_cursor),
    SYM(get_key),
    SYM(get_mouse_button),
    SYM(clipboard_get),
    SYM(clipboard_set),
    SYM(context_info),
};

#define N_SYMS (sizeof(k_symbols) / sizeof(k_symbols[0]))

static void cube_load_failed(const char *fmt, ...) {
    va_list ap;
    va_start(ap, fmt);
    vsnprintf(g_load_err, sizeof(g_load_err), fmt, ap);
    va_end(ap);
    g_loaded = 0;
}

static int cube_try_open(const char *path, void **handle_out) {
    void *h = dlopen(path, RTLD_NOW | RTLD_LOCAL);
    if (h) {
        *handle_out = h;
        return 0;
    }
    return -1;
}

static void cube_load_once(void) {
    memset(&g_cube, 0, sizeof(g_cube));

    const char *candidates[] = {
        "libcubeglfw.so",
        "android/app/src/main/cpp/cubeglfw/build/host/libcubeglfw.so",
        "android/app/src/main/cpp/cubelwjgl/build/host/libcubeglfw.so",
        "build/host/libcubeglfw.so",
        "libcubeglfw.so.0",
    };

    void *h = NULL;
    char tried[1024];
    tried[0] = '\0';

    const char *env = getenv("CUBEGLFW_PATH");
    if (env && *env) {
        if (cube_try_open(env, &h) == 0) {
            snprintf(tried, sizeof(tried), "env CUBEGLFW_PATH=%s", env);
        }
    }

    for (size_t i = 0; h == NULL && i < sizeof(candidates) / sizeof(candidates[0]); i++) {
        if (cube_try_open(candidates[i], &h) == 0) {
            snprintf(tried, sizeof(tried), "%s", candidates[i]);
        }
    }

    if (!h) {
        cube_load_failed("dlopen libcubeglfw.so failed: %s (tried: %s, CUBEGLFW_PATH=%s)",
                         dlerror(), tried, env ? env : "(unset)");
        return;
    }

    g_cube.handle = h;
    int missing = 0;
    char miss[512] = {0};

    for (size_t i = 0; i < N_SYMS; i++) {
        void *fn = dlsym(h, k_symbols[i].sym);
        if (!fn) {
            missing++;
            snprintf(miss + strlen(miss), sizeof(miss) - strlen(miss), "%s ", k_symbols[i].sym);
        } else {
            *(void **)((char *)&g_cube + k_symbols[i].off) = fn;
        }
    }

    if (missing > 0) {
        const char *detail = g_cube.last_error ? g_cube.last_error() : "(no last_error)";
        cube_load_failed("libcubeglfw.so missing symbols: [%s] platform last_error=%s (opened via %s)",
                         miss, detail, tried);
        return;
    }

    g_loaded = 1;
}

int cube_dispatch_ensure(char *err_msg, size_t err_size) {
    pthread_once(&g_once, cube_load_once);
    if (!g_loaded) {
        snprintf(err_msg, err_size, "%s", g_load_err);
        return -1;
    }
    return 0;
}

/* ------------------------------------------------------------------ */
/* GL 符号缓存                                                         */
/* ------------------------------------------------------------------ */

#define GL_CACHE_SIZE 384

static struct {
    char name[64];
    void *fn;
} gl_cache[GL_CACHE_SIZE];
static int gl_cache_count = 0;
static pthread_mutex_t gl_cache_lock = PTHREAD_MUTEX_INITIALIZER;

void *cube_gl_resolve(const char *name) {
    if (!g_loaded || !g_cube.get_proc) return NULL;

    pthread_mutex_lock(&gl_cache_lock);
    for (int i = 0; i < gl_cache_count; i++) {
        if (strcmp(gl_cache[i].name, name) == 0) {
            void *fn = gl_cache[i].fn;
            pthread_mutex_unlock(&gl_cache_lock);
            return fn;
        }
    }
    void *fn = g_cube.get_proc(name);
    if (fn && gl_cache_count < GL_CACHE_SIZE) {
        strncpy(gl_cache[gl_cache_count].name, name, 63);
        gl_cache[gl_cache_count].name[63] = '\0';
        gl_cache[gl_cache_count].fn = fn;
        gl_cache_count++;
    }
    pthread_mutex_unlock(&gl_cache_lock);
    return fn;
}

/* ------------------------------------------------------------------ */
/* JNI 辅助                                                            */
/* ------------------------------------------------------------------ */

static void cube_throw_unsat(JNIEnv *env, const char *name) {
    char buf[1024];
    char err[768];
    if (cube_dispatch_ensure(err, sizeof(err)) != 0) {
        snprintf(buf, sizeof(buf), "GL function %s unavailable: platform layer not loaded: %s", name, err);
    } else {
        snprintf(buf, sizeof(buf), "GL function %s unresolved (cube_window_get_proc returned NULL)", name);
    }
    (*env)->ThrowNew(env, (*env)->FindClass(env, "java/lang/UnsatisfiedLinkError"), buf);
}

static void cube_throw_runtime(JNIEnv *env, const char *msg) {
    (*env)->ThrowNew(env, (*env)->FindClass(env, "java/lang/RuntimeException"), msg);
}

static void cube_throw_illegal(JNIEnv *env, const char *msg) {
    (*env)->ThrowNew(env, (*env)->FindClass(env, "java/lang/IllegalArgumentException"), msg);
}

/* 取平台层错误文本，拼到异常消息里。 */
static const char *cube_platform_err(void) {
    if (g_loaded && g_cube.last_error) return g_cube.last_error();
    return "(platform layer not loaded)";
}

static jstring cube_utf8_jstr(JNIEnv *env, const char *s) {
    if (!s) return NULL;
    return (*env)->NewStringUTF(env, s);
}

/* 事件派发回 Java（GLFW 静态 dispatch* 方法）。 */
static void cube_dispatch_event(JNIEnv *env, const CubeLWJGLEvent *ev, jlong window) {
    jclass cls = (*env)->FindClass(env, "org/lwjgl/glfw/GLFW");
    if (!cls) return;

    if (ev->type == CUBE_LWJGL_EV_KEY) {
        jmethodID m = (*env)->GetStaticMethodID(env, cls, "dispatchKey", "(JIIIV)V");
        if (m) (*env)->CallStaticVoidMethod(env, cls, m, window, ev->a, ev->b, ev->c);
    } else if (ev->type == CUBE_LWJGL_EV_MOUSE_BUTTON) {
        jmethodID m = (*env)->GetStaticMethodID(env, cls, "dispatchMouseButton", "(JIIIV)V");
        if (m) (*env)->CallStaticVoidMethod(env, cls, m, window, ev->a, ev->b, ev->c);
    } else if (ev->type == CUBE_LWJGL_EV_CURSOR_POS) {
        jmethodID m = (*env)->GetStaticMethodID(env, cls, "dispatchCursorPos", "(JDDV)V");
        if (m) (*env)->CallStaticVoidMethod(env, cls, m, window, ev->x, ev->y);
    }
}

static void cube_poll_events(JNIEnv *env, int wait) {
    char err[768];
    if (cube_dispatch_ensure(err, sizeof(err)) != 0) {
        cube_throw_unsat(env, "glfwPollEvents");
        return;
    }
    CubeLWJGLEvent ev;
    /* 平台层没有显式 wait 原语；wait 模式下短暂让出 CPU，直到拿到事件或队列空。 */
    do {
        while (g_cube.next_event(NULL, &ev)) {
            cube_dispatch_event(env, &ev, 0);
        }
        if (wait) {
            struct timespec ts = {0, 2 * 1000 * 1000};
            nanosleep(&ts, NULL);
        }
    } while (wait && g_cube.next_event(NULL, &ev));
}

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *reserved) {
    (void)vm; (void)reserved;
    /* 只做静态初始化；平台层在首次真实调用时懒加载。 */
    return JNI_VERSION_1_6;
}

/* ================================================================== */
/* org.lwjgl.system.MemoryUtil                                         */
/* ================================================================== */

JNIEXPORT jlong JNICALL Java_org_lwjgl_system_MemoryUtil_nmemAlloc(JNIEnv *env, jclass cls, jlong size) {
    (void)cls;
    if (size <= 0) return 0;
    void *p = malloc((size_t)size);
    return (jlong)(intptr_t)p;
}

JNIEXPORT void JNICALL Java_org_lwjgl_system_MemoryUtil_nmemFree(JNIEnv *env, jclass cls, jlong address) {
    (void)env; (void)cls;
    if (address != 0) free((void *)(intptr_t)address);
}

JNIEXPORT jobject JNICALL Java_org_lwjgl_system_MemoryUtil_nmemByteBuffer(JNIEnv *env, jclass cls, jlong address, jint capacity) {
    (void)cls;
    if (address == 0 || capacity < 0) return NULL;
    return (*env)->NewDirectByteBuffer(env, (void *)(intptr_t)address, (jlong)capacity);
}

JNIEXPORT jstring JNICALL Java_org_lwjgl_system_MemoryUtil_nmemString(JNIEnv *env, jclass cls, jlong address, jint length, jboolean ascii) {
    (void)cls; (void)ascii;
    if (address == 0) return NULL;
    const unsigned char *base = (const unsigned char *)(intptr_t)address;
    int n = 0;
    int limit = length < 0 ? 1024 * 1024 : length;
    while (n < limit && base[n] != 0) n++;
    return (*env)->NewStringUTF(env, (const char *)base);
}

/* ================================================================== */
/* org.lwjgl.glfw.GLFW                                                 */
/* ================================================================== */

JNIEXPORT jboolean JNICALL Java_org_lwjgl_glfw_GLFW_nglfwInit(JNIEnv *env, jclass cls) {
    (void)cls;
    char err[768];
    if (cube_dispatch_ensure(err, sizeof(err)) != 0) {
        cube_throw_unsat(env, "glfwInit");
        return JNI_FALSE;
    }
    return g_cube.init() == 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwTerminate(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    if (g_loaded && g_cube.terminate) g_cube.terminate();
}

JNIEXPORT jlong JNICALL Java_org_lwjgl_glfw_GLFW_nglfwCreateWindow(JNIEnv *env, jclass cls,
        jint width, jint height, jlong titleAddr, jlong monitor, jlong share) {
    (void)cls; (void)monitor; (void)share;
    char err[768];
    if (cube_dispatch_ensure(err, sizeof(err)) != 0) {
        cube_throw_unsat(env, "glfwCreateWindow");
        return 0;
    }
    const char *title = (const char *)(intptr_t)titleAddr;
    void *w = g_cube.create_pbuffer(width, height);
    if (!w) {
        char buf[768];
        snprintf(buf, sizeof(buf), "glfwCreateWindow failed: platform returned NULL; last_error=%s", cube_platform_err());
        cube_throw_runtime(env, buf);
        return 0;
    }
    if (title && g_cube.set_title) g_cube.set_title(w, title);
    return (jlong)(intptr_t)w;
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwDestroyWindow(JNIEnv *env, jclass cls, jlong window) {
    (void)env; (void)cls;
    if (g_loaded && window != 0 && g_cube.destroy) g_cube.destroy((void *)(intptr_t)window);
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwMakeContextCurrent(JNIEnv *env, jclass cls, jlong window) {
    (void)cls;
    char err[768];
    if (cube_dispatch_ensure(err, sizeof(err)) != 0) { cube_throw_unsat(env, "glfwMakeContextCurrent"); return; }
    g_cube.make_current((void *)(intptr_t)window);
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwSwapBuffers(JNIEnv *env, jclass cls, jlong window) {
    (void)cls;
    if (!g_loaded) { cube_throw_unsat(env, "glfwSwapBuffers"); return; }
    g_cube.swap((void *)(intptr_t)window);
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwSwapInterval(JNIEnv *env, jclass cls, jint interval) {
    (void)env; (void)cls; (void)interval;
    /* v1：平台层交换间隔由 EGL/后端默认值处理。 */
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwPollEvents(JNIEnv *env, jclass cls) {
    (void)cls;
    cube_poll_events(env, 0);
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwWaitEvents(JNIEnv *env, jclass cls) {
    (void)cls;
    cube_poll_events(env, 1);
}

JNIEXPORT jboolean JNICALL Java_org_lwjgl_glfw_GLFW_nglfwWindowShouldClose(JNIEnv *env, jclass cls, jlong window) {
    (void)cls;
    if (!g_loaded) { cube_throw_unsat(env, "glfwWindowShouldClose"); return JNI_FALSE; }
    return g_cube.should_close((void *)(intptr_t)window) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwSetWindowShouldClose(JNIEnv *env, jclass cls, jlong window, jboolean value) {
    (void)cls;
    if (!g_loaded) { cube_throw_unsat(env, "glfwSetWindowShouldClose"); return; }
    g_cube.set_should_close((void *)(intptr_t)window, value ? 1 : 0);
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwGetFramebufferSize(JNIEnv *env, jclass cls, jlong window, jlong outW, jlong outH) {
    (void)cls;
    if (!g_loaded) { cube_throw_unsat(env, "glfwGetFramebufferSize"); return; }
    int w = 0, h = 0;
    g_cube.framebuffer_size((void *)(intptr_t)window, &w, &h);
    if (outW) *(jint *)(intptr_t)outW = w;
    if (outH) *(jint *)(intptr_t)outH = h;
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwGetWindowSize(JNIEnv *env, jclass cls, jlong window, jlong outW, jlong outH) {
    (void)cls;
    if (!g_loaded) { cube_throw_unsat(env, "glfwGetWindowSize"); return; }
    int w = 0, h = 0;
    g_cube.size((void *)(intptr_t)window, &w, &h);
    if (outW) *(jint *)(intptr_t)outW = w;
    if (outH) *(jint *)(intptr_t)outH = h;
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwSetWindowSize(JNIEnv *env, jclass cls, jlong window, jint width, jint height) {
    (void)env; (void)cls; (void)window; (void)width; (void)height;
    /* v1：pbuffer/后端尺寸创建后固定，忽略 resize 请求。 */
}

JNIEXPORT jdouble JNICALL Java_org_lwjgl_glfw_GLFW_nglfwGetTime(JNIEnv *env, jclass cls) {
    (void)cls;
    if (!g_loaded) { cube_throw_unsat(env, "glfwGetTime"); return 0.0; }
    return g_cube.time();
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwSetWindowTitle(JNIEnv *env, jclass cls, jlong window, jlong titleAddr) {
    (void)cls;
    if (!g_loaded) { cube_throw_unsat(env, "glfwSetWindowTitle"); return; }
    g_cube.set_title((void *)(intptr_t)window, (const char *)(intptr_t)titleAddr);
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwShowWindow(JNIEnv *env, jclass cls, jlong window) {
    (void)cls;
    if (g_loaded && g_cube.set_visible) g_cube.set_visible((void *)(intptr_t)window, 1);
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwHideWindow(JNIEnv *env, jclass cls, jlong window) {
    (void)cls;
    if (g_loaded && g_cube.set_visible) g_cube.set_visible((void *)(intptr_t)window, 0);
}

JNIEXPORT jlong JNICALL Java_org_lwjgl_glfw_GLFW_nglfwGetProcAddress(JNIEnv *env, jclass cls, jlong nameAddr) {
    (void)cls;
    char err[768];
    if (cube_dispatch_ensure(err, sizeof(err)) != 0) { cube_throw_unsat(env, "glfwGetProcAddress"); return 0; }
    const char *name = (const char *)(intptr_t)nameAddr;
    void *fn = g_cube.get_proc(name);
    return (jlong)(intptr_t)fn;
}

JNIEXPORT jstring JNICALL Java_org_lwjgl_glfw_GLFW_nglfwGetVersionString(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    return cube_utf8_jstr(env, "3.3.0 CubeLauncher shim (libcubelwjgl)");
}

JNIEXPORT jint JNICALL Java_org_lwjgl_glfw_GLFW_nglfwGetError(JNIEnv *env, jclass cls, jlong outDescAddr) {
    (void)cls;
    if (outDescAddr) {
        const char *msg = g_loaded && g_cube.last_error ? g_cube.last_error() : "no error";
        strncpy((char *)(intptr_t)outDescAddr, msg, 255);
        ((char *)(intptr_t)outDescAddr)[255] = '\0';
    }
    return 0;
}

JNIEXPORT jstring JNICALL Java_org_lwjgl_glfw_GLFW_nglfwGetClipboardString(JNIEnv *env, jclass cls, jlong window) {
    (void)cls; (void)window;
    if (!g_loaded) { cube_throw_unsat(env, "glfwGetClipboardString"); return NULL; }
    return cube_utf8_jstr(env, g_cube.clipboard_get());
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwSetClipboardString(JNIEnv *env, jclass cls, jlong window, jlong textAddr) {
    (void)cls; (void)window;
    if (!g_loaded) { cube_throw_unsat(env, "glfwSetClipboardString"); return; }
    g_cube.clipboard_set((const char *)(intptr_t)textAddr);
}

JNIEXPORT jlong JNICALL Java_org_lwjgl_glfw_GLFW_nglfwGetCurrentContext(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    /* v1：单上下文模型，返回非零占位；真实当前句柄由平台层持有。 */
    return g_loaded ? 1L : 0L;
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwGetCursorPos(JNIEnv *env, jclass cls, jlong window, jlong outX, jlong outY) {
    (void)cls;
    if (!g_loaded) { cube_throw_unsat(env, "glfwGetCursorPos"); return; }
    double x = 0, y = 0;
    g_cube.get_cursor((void *)(intptr_t)window, &x, &y);
    if (outX) *(jdouble *)(intptr_t)outX = x;
    if (outY) *(jdouble *)(intptr_t)outY = y;
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwSetCursorPos(JNIEnv *env, jclass cls, jlong window, jdouble x, jdouble y) {
    (void)cls;
    if (!g_loaded) { cube_throw_unsat(env, "glfwSetCursorPos"); return; }
    g_cube.set_cursor((void *)(intptr_t)window, x, y);
}

JNIEXPORT jint JNICALL Java_org_lwjgl_glfw_GLFW_nglfwGetKey(JNIEnv *env, jclass cls, jlong window, jint key) {
    (void)cls;
    if (!g_loaded) { cube_throw_unsat(env, "glfwGetKey"); return -1; }
    return g_cube.get_key((void *)(intptr_t)window, key);
}

JNIEXPORT jint JNICALL Java_org_lwjgl_glfw_GLFW_nglfwGetMouseButton(JNIEnv *env, jclass cls, jlong window, jint button) {
    (void)cls;
    if (!g_loaded) { cube_throw_unsat(env, "glfwGetMouseButton"); return -1; }
    return g_cube.get_mouse_button((void *)(intptr_t)window, button);
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwSetInputMode(JNIEnv *env, jclass cls, jlong window, jint mode, jint value) {
    (void)env; (void)cls; (void)window; (void)mode; (void)value;
    /* v1：输入模式缓存于平台层；无后端操作。 */
}

JNIEXPORT jint JNICALL Java_org_lwjgl_glfw_GLFW_nglfwGetInputMode(JNIEnv *env, jclass cls, jlong window, jint mode) {
    (void)env; (void)cls; (void)window; (void)mode;
    return 0;
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwWindowHint(JNIEnv *env, jclass cls, jint hint, jint value) {
    (void)env; (void)cls; (void)hint; (void)value;
    /* v1：提示由创建窗口时后端默认值覆盖；缓存留待后续版本。 */
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_GLFW_nglfwDefaultWindowHints(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
}

JNIEXPORT jstring JNICALL Java_org_lwjgl_glfw_GLFW_nglfwGetKeyName(JNIEnv *env, jclass cls, jint key, jint scancode) {
    (void)cls; (void)key; (void)scancode;
    return cube_utf8_jstr(env, "");
}

/* ================================================================== */
/* org.lwjgl.glfw.CubeWindowBridge                                     */
/* ================================================================== */

JNIEXPORT jlong JNICALL Java_org_lwjgl_glfw_CubeWindowBridge_ncreateFromNativeHandle(JNIEnv *env, jclass cls, jlong handle, jint width, jint height) {
    (void)cls;
    char err[768];
    if (cube_dispatch_ensure(err, sizeof(err)) != 0) { cube_throw_unsat(env, "createFromNativeHandle"); return 0; }
    void *w = g_cube.create_from_native_handle((void *)(intptr_t)handle, width, height);
    if (!w) {
        char buf[768];
        snprintf(buf, sizeof(buf), "createFromNativeHandle failed; last_error=%s", cube_platform_err());
        cube_throw_runtime(env, buf);
    }
    return (jlong)(intptr_t)w;
}

JNIEXPORT jlong JNICALL Java_org_lwjgl_glfw_CubeWindowBridge_ncreatePbuffer(JNIEnv *env, jclass cls, jint width, jint height) {
    (void)cls;
    char err[768];
    if (cube_dispatch_ensure(err, sizeof(err)) != 0) { cube_throw_unsat(env, "createPbuffer"); return 0; }
    void *w = g_cube.create_pbuffer(width, height);
    if (!w) cube_throw_runtime(env, "createPbuffer failed: platform returned NULL");
    return (jlong)(intptr_t)w;
}

JNIEXPORT jstring JNICALL Java_org_lwjgl_glfw_CubeWindowBridge_ncontextInfo(JNIEnv *env, jclass cls, jlong window) {
    (void)cls;
    if (!g_loaded) { cube_throw_unsat(env, "contextInfo"); return NULL; }
    return cube_utf8_jstr(env, g_cube.context_info((void *)(intptr_t)window));
}

JNIEXPORT jint JNICALL Java_org_lwjgl_glfw_CubeWindowBridge_nreadPixels(JNIEnv *env, jclass cls,
        jlong window, jint x, jint y, jint width, jint height, jlong pixelsAddr) {
    (void)cls;
    if (!g_loaded) { cube_throw_unsat(env, "readPixels"); return -1; }
    if (!pixelsAddr) { cube_throw_illegal(env, "readPixels: null buffer"); return -1; }
    return g_cube.read_pixels((void *)(intptr_t)window, x, y, width, height, (unsigned char *)(intptr_t)pixelsAddr);
}

JNIEXPORT void JNICALL Java_org_lwjgl_glfw_CubeWindowBridge_npushEvent(JNIEnv *env, jclass cls,
        jlong window, jint type, jint a, jint b, jint c, jdouble x, jdouble y) {
    (void)cls;
    if (!g_loaded) { cube_throw_unsat(env, "pushEvent"); return; }
    CubeLWJGLEvent ev;
    ev.type = type; ev.a = a; ev.b = b; ev.c = c; ev.x = x; ev.y = y;
    g_cube.push_event((void *)(intptr_t)window, &ev);
}
