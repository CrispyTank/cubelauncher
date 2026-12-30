/*
 * GLFW.java — CubeLauncher 自研 LWJGL3 兼容层（org.lwjgl.glfw.GLFW）
 *
 * 方法签名对齐 LWJGL 3.3.x；窗口句柄以 long 透传到 native（CubeWindow*）。
 * 平台层 libcubeglfw.so 由 native 胶水运行期 dlopen，本类不静态依赖。
 *
 * 本文件为 CubeLauncher 自研实现，未使用任何 PojavLauncher / PojavLib 代码。
 */
package org.lwjgl.glfw;

import org.lwjgl.system.Loader;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.DoubleBuffer;
import java.nio.IntBuffer;

public final class GLFW {

    static {
        Loader.load();
    }

    private GLFW() {
    }

    // ==================================================================
    // 常量
    // ==================================================================

    public static final int GLFW_TRUE = 1;
    public static final int GLFW_FALSE = 0;

    public static final int GLFW_RELEASE = 0;
    public static final int GLFW_PRESS = 1;
    public static final int GLFW_REPEAT = 2;

    public static final int GLFW_MOUSE_BUTTON_LEFT = 0;
    public static final int GLFW_MOUSE_BUTTON_RIGHT = 1;
    public static final int GLFW_MOUSE_BUTTON_MIDDLE = 2;

    public static final int GLFW_MOD_SHIFT = 0x0001;
    public static final int GLFW_MOD_CONTROL = 0x0002;
    public static final int GLFW_MOD_ALT = 0x0004;
    public static final int GLFW_MOD_SUPER = 0x0008;
    public static final int GLFW_MOD_CAPS_LOCK = 0x0010;
    public static final int GLFW_MOD_NUM_LOCK = 0x0020;

    // --- 错误码 ---
    public static final int GLFW_NOT_INITIALIZED = 0x00010001;
    public static final int GLFW_NO_CURRENT_CONTEXT = 0x00010002;
    public static final int GLFW_INVALID_ENUM = 0x00010003;
    public static final int GLFW_INVALID_VALUE = 0x00010004;
    public static final int GLFW_OUT_OF_MEMORY = 0x00010005;
    public static final int GLFW_API_UNAVAILABLE = 0x00010006;
    public static final int GLFW_VERSION_UNAVAILABLE = 0x00010007;
    public static final int GLFW_PLATFORM_ERROR = 0x00010008;
    public static final int GLFW_FORMAT_UNAVAILABLE = 0x00010009;
    public static final int GLFW_NO_WINDOW_CONTEXT = 0x0001000A;
    public static final int GLFW_CURSOR_UNAVAILABLE = 0x0001000B;

    // --- 窗口提示：通用 ---
    public static final int GLFW_FOCUSED = 0x00020001;
    public static final int GLFW_ICONIFIED = 0x00020002;
    public static final int GLFW_RESIZABLE = 0x00020003;
    public static final int GLFW_VISIBLE = 0x00020004;
    public static final int GLFW_DECORATED = 0x00020005;
    public static final int GLFW_FLOATING = 0x00020006;
    public static final int GLFW_MAXIMIZED = 0x00020007;
    public static final int GLFW_CENTER_CURSOR = 0x00020008;
    public static final int GLFW_TRANSPARENT_FRAMEBUFFER = 0x00020009;
    public static final int GLFW_FOCUS_ON_SHOW = 0x0002000C;
    public static final int GLFW_SCALE_TO_MONITOR = 0x0002200D;

    // --- 窗口提示：帧缓冲 ---
    public static final int GLFW_RED_BITS = 0x00021001;
    public static final int GLFW_GREEN_BITS = 0x00021002;
    public static final int GLFW_BLUE_BITS = 0x00021003;
    public static final int GLFW_ALPHA_BITS = 0x00021004;
    public static final int GLFW_DEPTH_BITS = 0x00021005;
    public static final int GLFW_STENCIL_BITS = 0x00021006;
    public static final int GLFW_ACCUM_RED_BITS = 0x00021007;
    public static final int GLFW_ACCUM_GREEN_BITS = 0x00021008;
    public static final int GLFW_ACCUM_BLUE_BITS = 0x00021009;
    public static final int GLFW_ACCUM_ALPHA_BITS = 0x0002100A;
    public static final int GLFW_AUX_BUFFERS = 0x0002100B;
    public static final int GLFW_STEREO = 0x0002100C;
    public static final int GLFW_SAMPLES = 0x0002100D;
    public static final int GLFW_SRGB_CAPABLE = 0x0002100E;
    public static final int GLFW_REFRESH_RATE = 0x0002100F;
    public static final int GLFW_DOUBLEBUFFER = 0x00021010;

    // --- 窗口提示：上下文 ---
    public static final int GLFW_CLIENT_API = 0x00022001;
    public static final int GLFW_CONTEXT_VERSION_MAJOR = 0x00022002;
    public static final int GLFW_CONTEXT_VERSION_MINOR = 0x00022003;
    public static final int GLFW_CONTEXT_REVISION = 0x00022004;
    public static final int GLFW_CONTEXT_ROBUSTNESS = 0x00022005;
    public static final int GLFW_OPENGL_FORWARD_COMPAT = 0x00022006;
    public static final int GLFW_OPENGL_DEBUG_CONTEXT = 0x00022007;
    public static final int GLFW_OPENGL_PROFILE = 0x00022008;
    public static final int GLFW_CONTEXT_RELEASE_BEHAVIOR = 0x00022009;
    public static final int GLFW_CONTEXT_NO_ERROR = 0x0002200A;
    public static final int GLFW_CONTEXT_CREATION_API = 0x0002200B;

    public static final int GLFW_OPENGL_API = 0x00030001;
    public static final int GLFW_OPENGL_ES_API = 0x00030002;
    public static final int GLFW_NO_API = 0;

    public static final int GLFW_OPENGL_ANY_PROFILE = 0;
    public static final int GLFW_OPENGL_CORE_PROFILE = 0x00032001;
    public static final int GLFW_OPENGL_COMPAT_PROFILE = 0x00032002;

    public static final int GLFW_NO_ROBUSTNESS = 0;
    public static final int GLFW_OPENGL_NO_RESET_NOTIFICATION = 0x00031001;
    public static final int GLFW_OPENGL_LOSE_CONTEXT_ON_RESET = 0x00031002;

    public static final int GLFW_CURSOR = 0x00033001;
    public static final int GLFW_STICKY_KEYS = 0x00033002;
    public static final int GLFW_STICKY_MOUSE_BUTTONS = 0x00033003;
    public static final int GLFW_LOCK_KEY_MODS = 0x00033004;
    public static final int GLFW_RAW_MOUSE_MOTION = 0x00033005;

    public static final int GLFW_CURSOR_NORMAL = 0x00034001;
    public static final int GLFW_CURSOR_HIDDEN = 0x00034002;
    public static final int GLFW_CURSOR_DISABLED = 0x00034003;
    public static final int GLFW_CURSOR_CAPTURED = 0x00034004;

    // --- 键码 ---
    public static final int GLFW_KEY_SPACE = 32;
    public static final int GLFW_KEY_APOSTROPHE = 39;
    public static final int GLFW_KEY_COMMA = 44;
    public static final int GLFW_KEY_MINUS = 45;
    public static final int GLFW_KEY_PERIOD = 46;
    public static final int GLFW_KEY_SLASH = 47;
    public static final int GLFW_KEY_0 = 48;
    public static final int GLFW_KEY_1 = 49;
    public static final int GLFW_KEY_2 = 50;
    public static final int GLFW_KEY_3 = 51;
    public static final int GLFW_KEY_4 = 52;
    public static final int GLFW_KEY_5 = 53;
    public static final int GLFW_KEY_6 = 54;
    public static final int GLFW_KEY_7 = 55;
    public static final int GLFW_KEY_8 = 56;
    public static final int GLFW_KEY_9 = 57;
    public static final int GLFW_KEY_SEMICOLON = 59;
    public static final int GLFW_KEY_EQUAL = 61;
    public static final int GLFW_KEY_A = 65;
    public static final int GLFW_KEY_B = 66;
    public static final int GLFW_KEY_C = 67;
    public static final int GLFW_KEY_D = 68;
    public static final int GLFW_KEY_E = 69;
    public static final int GLFW_KEY_F = 70;
    public static final int GLFW_KEY_G = 71;
    public static final int GLFW_KEY_H = 72;
    public static final int GLFW_KEY_I = 73;
    public static final int GLFW_KEY_J = 74;
    public static final int GLFW_KEY_K = 75;
    public static final int GLFW_KEY_L = 76;
    public static final int GLFW_KEY_M = 77;
    public static final int GLFW_KEY_N = 78;
    public static final int GLFW_KEY_O = 79;
    public static final int GLFW_KEY_P = 80;
    public static final int GLFW_KEY_Q = 81;
    public static final int GLFW_KEY_R = 82;
    public static final int GLFW_KEY_S = 83;
    public static final int GLFW_KEY_T = 84;
    public static final int GLFW_KEY_U = 85;
    public static final int GLFW_KEY_V = 86;
    public static final int GLFW_KEY_W = 87;
    public static final int GLFW_KEY_X = 88;
    public static final int GLFW_KEY_Y = 89;
    public static final int GLFW_KEY_Z = 90;
    public static final int GLFW_KEY_LEFT_BRACKET = 91;
    public static final int GLFW_KEY_BACKSLASH = 92;
    public static final int GLFW_KEY_RIGHT_BRACKET = 93;
    public static final int GLFW_KEY_GRAVE_ACCENT = 96;
    public static final int GLFW_KEY_WORLD_1 = 161;
    public static final int GLFW_KEY_WORLD_2 = 162;
    public static final int GLFW_KEY_ESCAPE = 256;
    public static final int GLFW_KEY_ENTER = 257;
    public static final int GLFW_KEY_TAB = 258;
    public static final int GLFW_KEY_BACKSPACE = 259;
    public static final int GLFW_KEY_INSERT = 260;
    public static final int GLFW_KEY_DELETE = 261;
    public static final int GLFW_KEY_RIGHT = 262;
    public static final int GLFW_KEY_LEFT = 263;
    public static final int GLFW_KEY_DOWN = 264;
    public static final int GLFW_KEY_UP = 265;
    public static final int GLFW_KEY_PAGE_UP = 266;
    public static final int GLFW_KEY_PAGE_DOWN = 267;
    public static final int GLFW_KEY_HOME = 268;
    public static final int GLFW_KEY_END = 269;
    public static final int GLFW_KEY_CAPS_LOCK = 280;
    public static final int GLFW_KEY_SCROLL_LOCK = 281;
    public static final int GLFW_KEY_NUM_LOCK = 282;
    public static final int GLFW_KEY_PRINT_SCREEN = 283;
    public static final int GLFW_KEY_PAUSE = 284;
    public static final int GLFW_KEY_F1 = 290;
    public static final int GLFW_KEY_F2 = 291;
    public static final int GLFW_KEY_F3 = 292;
    public static final int GLFW_KEY_F4 = 293;
    public static final int GLFW_KEY_F5 = 294;
    public static final int GLFW_KEY_F6 = 295;
    public static final int GLFW_KEY_F7 = 296;
    public static final int GLFW_KEY_F8 = 297;
    public static final int GLFW_KEY_F9 = 298;
    public static final int GLFW_KEY_F10 = 299;
    public static final int GLFW_KEY_F11 = 300;
    public static final int GLFW_KEY_F12 = 301;
    public static final int GLFW_KEY_F13 = 302;
    public static final int GLFW_KEY_F14 = 303;
    public static final int GLFW_KEY_F15 = 304;
    public static final int GLFW_KEY_F16 = 305;
    public static final int GLFW_KEY_F17 = 306;
    public static final int GLFW_KEY_F18 = 307;
    public static final int GLFW_KEY_F19 = 308;
    public static final int GLFW_KEY_F20 = 309;
    public static final int GLFW_KEY_F21 = 310;
    public static final int GLFW_KEY_F22 = 311;
    public static final int GLFW_KEY_F23 = 312;
    public static final int GLFW_KEY_F24 = 313;
    public static final int GLFW_KEY_F25 = 314;
    public static final int GLFW_KEY_KP_0 = 320;
    public static final int GLFW_KEY_KP_1 = 321;
    public static final int GLFW_KEY_KP_2 = 322;
    public static final int GLFW_KEY_KP_3 = 323;
    public static final int GLFW_KEY_KP_4 = 324;
    public static final int GLFW_KEY_KP_5 = 325;
    public static final int GLFW_KEY_KP_6 = 326;
    public static final int GLFW_KEY_KP_7 = 327;
    public static final int GLFW_KEY_KP_8 = 328;
    public static final int GLFW_KEY_KP_9 = 329;
    public static final int GLFW_KEY_KP_DECIMAL = 330;
    public static final int GLFW_KEY_KP_DIVIDE = 331;
    public static final int GLFW_KEY_KP_MULTIPLY = 332;
    public static final int GLFW_KEY_KP_SUBTRACT = 333;
    public static final int GLFW_KEY_KP_ADD = 334;
    public static final int GLFW_KEY_KP_ENTER = 335;
    public static final int GLFW_KEY_KP_EQUAL = 336;
    public static final int GLFW_KEY_LEFT_SHIFT = 340;
    public static final int GLFW_KEY_LEFT_CONTROL = 341;
    public static final int GLFW_KEY_LEFT_ALT = 342;
    public static final int GLFW_KEY_LEFT_SUPER = 343;
    public static final int GLFW_KEY_RIGHT_SHIFT = 344;
    public static final int GLFW_KEY_RIGHT_CONTROL = 345;
    public static final int GLFW_KEY_RIGHT_ALT = 346;
    public static final int GLFW_KEY_RIGHT_SUPER = 347;
    public static final int GLFW_KEY_MENU = 348;

    // ==================================================================
    // 回调槽位（native 轮询事件时回调 dispatch*）
    // ==================================================================

    static GLFWErrorCallback errorCallback;
    static GLFWKeyCallback keyCallback;
    static GLFWMouseButtonCallback mouseButtonCallback;
    static GLFWCursorPosCallback cursorPosCallback;

    // ==================================================================
    // native 方法
    // ==================================================================

    private static native boolean nglfwInit();
    private static native void nglfwTerminate();
    private static native long nglfwCreateWindow(int width, int height, long titleAddr, long monitor, long share);
    private static native void nglfwDestroyWindow(long window);
    private static native void nglfwMakeContextCurrent(long window);
    private static native void nglfwSwapBuffers(long window);
    private static native void nglfwSwapInterval(int interval);
    private static native void nglfwPollEvents();
    private static native void nglfwWaitEvents();
    private static native boolean nglfwWindowShouldClose(long window);
    private static native void nglfwSetWindowShouldClose(long window, boolean value);
    private static native void nglfwGetFramebufferSize(long window, long outW, long outH);
    private static native void nglfwGetWindowSize(long window, long outW, long outH);
    private static native void nglfwSetWindowSize(long window, int width, int height);
    private static native double nglfwGetTime();
    private static native void nglfwSetWindowTitle(long window, long titleAddr);
    private static native void nglfwShowWindow(long window);
    private static native void nglfwHideWindow(long window);
    private static native long nglfwGetProcAddress(long nameAddr);
    private static native String nglfwGetVersionString();
    private static native int nglfwGetError(long outDescAddr);
    private static native String nglfwGetClipboardString(long window);
    private static native void nglfwSetClipboardString(long window, long textAddr);
    private static native long nglfwGetCurrentContext();
    private static native void nglfwGetCursorPos(long window, long outX, long outY);
    private static native void nglfwSetCursorPos(long window, double x, double y);
    private static native int nglfwGetKey(long window, int key);
    private static native int nglfwGetMouseButton(long window, int button);
    private static native void nglfwSetInputMode(long window, int mode, int value);
    private static native int nglfwGetInputMode(long window, int mode);
    private static native void nglfwWindowHint(int hint, int value);
    private static native void nglfwDefaultWindowHints();
    private static native String nglfwGetKeyName(int key, int scancode);

    // ==================================================================
    // 包装方法
    // ==================================================================

    public static boolean glfwInit() {
        return nglfwInit();
    }

    public static void glfwTerminate() {
        nglfwTerminate();
    }

    public static void glfwDefaultWindowHints() {
        nglfwDefaultWindowHints();
    }

    public static void glfwWindowHint(int hint, int value) {
        nglfwWindowHint(hint, value);
    }

    public static long glfwCreateWindow(int width, int height, CharSequence title, long monitor, long share) {
        long titleAddr = MemoryUtil.memAllocUTF8(title == null ? "" : title);
        try {
            return nglfwCreateWindow(width, height, titleAddr, monitor, share);
        } finally {
            MemoryUtil.memFree(titleAddr);
        }
    }

    public static long glfwCreateWindow(int width, int height, CharSequence title) {
        return glfwCreateWindow(width, height, title, 0L, 0L);
    }

    public static void glfwDestroyWindow(long window) {
        nglfwDestroyWindow(window);
    }

    public static void glfwMakeContextCurrent(long window) {
        nglfwMakeContextCurrent(window);
    }

    public static long glfwGetCurrentContext() {
        return nglfwGetCurrentContext();
    }

    public static void glfwSwapBuffers(long window) {
        nglfwSwapBuffers(window);
    }

    public static void glfwSwapInterval(int interval) {
        nglfwSwapInterval(interval);
    }

    public static void glfwPollEvents() {
        nglfwPollEvents();
    }

    public static void glfwWaitEvents() {
        nglfwWaitEvents();
    }

    public static boolean glfwWindowShouldClose(long window) {
        return nglfwWindowShouldClose(window);
    }

    public static void glfwSetWindowShouldClose(long window, boolean value) {
        nglfwSetWindowShouldClose(window, value);
    }

    public static void glfwGetFramebufferSize(long window, int[] width, int[] height) {
        long w = MemoryUtil.nmemAlloc(4);
        long h = MemoryUtil.nmemAlloc(4);
        try {
            nglfwGetFramebufferSize(window, w, h);
            if (width != null && width.length > 0) width[0] = MemoryUtil.memGetInt(w);
            if (height != null && height.length > 0) height[0] = MemoryUtil.memGetInt(h);
        } finally {
            MemoryUtil.memFree(w);
            MemoryUtil.memFree(h);
        }
    }

    public static void glfwGetFramebufferSize(long window, IntBuffer width, IntBuffer height) {
        nglfwGetFramebufferSize(window,
                width == null ? 0L : MemoryUtil.memAddress(width),
                height == null ? 0L : MemoryUtil.memAddress(height));
    }

    public static void glfwGetWindowSize(long window, int[] width, int[] height) {
        long w = MemoryUtil.nmemAlloc(4);
        long h = MemoryUtil.nmemAlloc(4);
        try {
            nglfwGetWindowSize(window, w, h);
            if (width != null && width.length > 0) width[0] = MemoryUtil.memGetInt(w);
            if (height != null && height.length > 0) height[0] = MemoryUtil.memGetInt(h);
        } finally {
            MemoryUtil.memFree(w);
            MemoryUtil.memFree(h);
        }
    }

    public static void glfwGetWindowSize(long window, IntBuffer width, IntBuffer height) {
        nglfwGetWindowSize(window,
                width == null ? 0L : MemoryUtil.memAddress(width),
                height == null ? 0L : MemoryUtil.memAddress(height));
    }

    public static void glfwSetWindowSize(long window, int width, int height) {
        nglfwSetWindowSize(window, width, height);
    }

    public static double glfwGetTime() {
        return nglfwGetTime();
    }

    public static void glfwSetWindowTitle(long window, CharSequence title) {
        long addr = MemoryUtil.memAllocUTF8(title == null ? "" : title);
        try {
            nglfwSetWindowTitle(window, addr);
        } finally {
            MemoryUtil.memFree(addr);
        }
    }

    public static void glfwShowWindow(long window) {
        nglfwShowWindow(window);
    }

    public static void glfwHideWindow(long window) {
        nglfwHideWindow(window);
    }

    public static long glfwGetProcAddress(CharSequence name) {
        long addr = MemoryUtil.memAllocASCII(name == null ? "" : name);
        try {
            return nglfwGetProcAddress(addr);
        } finally {
            MemoryUtil.memFree(addr);
        }
    }

    public static String glfwGetVersionString() {
        return nglfwGetVersionString();
    }

    public static void glfwGetVersion(int[] major, int[] minor, int[] rev) {
        // v1：固定 3.3.0
        if (major != null && major.length > 0) major[0] = 3;
        if (minor != null && minor.length > 0) minor[0] = 3;
        if (rev != null && rev.length > 0) rev[0] = 0;
    }

    public static int glfwGetError(ByteBuffer description) {
        long addr = description == null ? 0L : MemoryUtil.memAddress(description);
        return nglfwGetError(addr);
    }

    public static String glfwGetClipboardString(long window) {
        return nglfwGetClipboardString(window);
    }

    public static void glfwSetClipboardString(long window, CharSequence string) {
        long addr = MemoryUtil.memAllocUTF8(string == null ? "" : string);
        try {
            nglfwSetClipboardString(window, addr);
        } finally {
            MemoryUtil.memFree(addr);
        }
    }

    public static void glfwGetCursorPos(long window, double[] xpos, double[] ypos) {
        long x = MemoryUtil.nmemAlloc(8);
        long y = MemoryUtil.nmemAlloc(8);
        try {
            nglfwGetCursorPos(window, x, y);
            if (xpos != null && xpos.length > 0) xpos[0] = MemoryUtil.memGetDouble(x);
            if (ypos != null && ypos.length > 0) ypos[0] = MemoryUtil.memGetDouble(y);
        } finally {
            MemoryUtil.memFree(x);
            MemoryUtil.memFree(y);
        }
    }

    public static void glfwGetCursorPos(long window, DoubleBuffer xpos, DoubleBuffer ypos) {
        nglfwGetCursorPos(window,
                xpos == null ? 0L : MemoryUtil.memAddress(xpos),
                ypos == null ? 0L : MemoryUtil.memAddress(ypos));
    }

    public static void glfwSetCursorPos(long window, double xpos, double ypos) {
        nglfwSetCursorPos(window, xpos, ypos);
    }

    public static int glfwGetKey(long window, int key) {
        return nglfwGetKey(window, key);
    }

    public static int glfwGetMouseButton(long window, int button) {
        return nglfwGetMouseButton(window, button);
    }

    public static void glfwSetInputMode(long window, int mode, int value) {
        nglfwSetInputMode(window, mode, value);
    }

    public static int glfwGetInputMode(long window, int mode) {
        return nglfwGetInputMode(window, mode);
    }

    public static String glfwGetKeyName(int key, int scancode) {
        return nglfwGetKeyName(key, scancode);
    }

    // --- 回调 setter ---

    public static GLFWErrorCallback glfwSetErrorCallback(GLFWErrorCallbackI callback) {
        GLFWErrorCallback old = errorCallback;
        errorCallback = callback == null ? null : (callback instanceof GLFWErrorCallback ? (GLFWErrorCallback) callback : new GLFWErrorCallback(callback));
        return old;
    }

    public static GLFWKeyCallback glfwSetKeyCallback(long window, GLFWKeyCallbackI callback) {
        GLFWKeyCallback old = keyCallback;
        keyCallback = callback == null ? null : (callback instanceof GLFWKeyCallback ? (GLFWKeyCallback) callback : new GLFWKeyCallback(callback));
        return old;
    }

    public static GLFWMouseButtonCallback glfwSetMouseButtonCallback(long window, GLFWMouseButtonCallbackI callback) {
        GLFWMouseButtonCallback old = mouseButtonCallback;
        mouseButtonCallback = callback == null ? null : (callback instanceof GLFWMouseButtonCallback ? (GLFWMouseButtonCallback) callback : new GLFWMouseButtonCallback(callback));
        return old;
    }

    public static GLFWCursorPosCallback glfwSetCursorPosCallback(long window, GLFWCursorPosCallbackI callback) {
        GLFWCursorPosCallback old = cursorPosCallback;
        cursorPosCallback = callback == null ? null : (callback instanceof GLFWCursorPosCallback ? (GLFWCursorPosCallback) callback : new GLFWCursorPosCallback(callback));
        return old;
    }

    // ==================================================================
    // native 派发入口（C 侧回调这些静态方法）
    // ==================================================================

    static void dispatchError(int error, long description) {
        GLFWErrorCallback.dispatch(error, description);
    }

    static void dispatchKey(long window, int key, int action, int mods) {
        GLFWKeyCallback.dispatch(window, key, action, mods);
    }

    static void dispatchMouseButton(long window, int button, int action, int mods) {
        GLFWMouseButtonCallback.dispatch(window, button, action, mods);
    }

    static void dispatchCursorPos(long window, double x, double y) {
        GLFWCursorPosCallback.dispatch(window, x, y);
    }
}
