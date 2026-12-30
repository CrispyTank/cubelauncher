/*
 * CubeWindowBridge.java — CubeLauncher 自有扩展（非 LWJGL 标准 API）
 *
 * 说明：本类不属于上游 LWJGL3，是 CubeLauncher 为对接自研平台层 libcubeglfw.so
 * 而增加的桥接入口。Minecraft 字节码不会直接调用本类；仅启动器/自检程序使用。
 *
 * 句柄语义与 GLFW 一致：long 透传 CubeWindow*。
 */
package org.lwjgl.glfw;

import org.lwjgl.system.Loader;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

public final class CubeWindowBridge {

    static {
        Loader.load();
    }

    private CubeWindowBridge() {
    }

    /** 从 ANativeWindow*（Android）建窗口；宽高传 0 跟随 surface。返回窗口句柄，0 表示失败。 */
    public static long createFromNativeHandle(long handle, int width, int height) {
        return ncreateFromNativeHandle(handle, width, height);
    }

    /** 建离屏 pbuffer 窗口（host 冒烟 / 无 Surface 自检）。 */
    public static long createPbuffer(int width, int height) {
        return ncreatePbuffer(width, height);
    }

    /** 平台层上下文信息（EGL/GLES 版本 + renderer），供自检界面展示。 */
    public static String contextInfo(long window) {
        return ncontextInfo(window);
    }

    /** 读回 RGBA8 像素；返回 0 成功，负值失败。 */
    public static int readPixels(long window, int x, int y, int width, int height, ByteBuffer pixels) {
        if (pixels != null && !pixels.isDirect()) {
            throw new IllegalArgumentException("readPixels: buffer is not direct");
        }
        long addr = pixels == null ? 0L : MemoryUtil.memAddress(pixels);
        return nreadPixels(window, x, y, width, height, addr);
    }

    /** 读回 RGBA8 像素（堆外地址版本）。 */
    public static int readPixels(long window, int x, int y, int width, int height, long pixelsAddr) {
        return nreadPixels(window, x, y, width, height, pixelsAddr);
    }

    /** 向平台层事件队列推入一个事件（类型见 cube_window.h CUBE_EV_*）。 */
    public static void pushEvent(long window, int type, int a, int b, int c, double x, double y) {
        npushEvent(window, type, a, b, c, x, y);
    }

    // --- native ---

    private static native long ncreateFromNativeHandle(long handle, int width, int height);
    private static native long ncreatePbuffer(int width, int height);
    private static native String ncontextInfo(long window);
    private static native int nreadPixels(long window, int x, int y, int width, int height, long pixelsAddr);
    private static native void npushEvent(long window, int type, int a, int b, int c, double x, double y);
}
