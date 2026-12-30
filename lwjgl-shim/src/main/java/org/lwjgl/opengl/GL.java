/*
 * GL.java — CubeLauncher 自研 LWJGL3 兼容层（org.lwjgl.opengl.GL）
 *
 * createCapabilities()：经 native 胶水解析 glGetString，填版本号与扩展布尔位。
 * GL 函数符号一律由平台层 cube_window_get_proc 惰性解析 + 缓存（在 native 侧）。
 */
package org.lwjgl.opengl;

import org.lwjgl.system.Loader;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.FloatBuffer;

public final class GL {

    static {
        Loader.load();
    }

    private static GLCapabilities capabilities;

    private GL() {
    }

    public static GLCapabilities createCapabilities() {
        String version = nglGetString(GL11.GL_VERSION);
        String renderer = nglGetString(GL11.GL_RENDERER);
        String vendor = nglGetString(GL11.GL_VENDOR);
        if (version == null || version.isEmpty()) {
            throw new IllegalStateException("glGetString(GL_VERSION) returned empty; no current GL context?");
        }

        GLCapabilities caps = new GLCapabilities();
        caps.GL_VERSION = version;
        caps.GL_RENDERER = renderer == null ? "" : renderer;
        caps.GL_VENDOR = vendor == null ? "" : vendor;

        // 解析 "OpenGL ES 2.0" / "4.6 (Core Profile)" / "OpenGL ES 3.2 Mesa ..."
        String v = version.trim();
        boolean es = v.startsWith("OpenGL ES");
        caps.GLES = es;
        String numeric = v;
        if (es) {
            numeric = v.substring("OpenGL ES".length()).trim();
            if (numeric.startsWith("SC") || numeric.startsWith("COMPAT")) numeric = numeric.substring(2).trim();
        }
        int major = 0, minor = 0;
        StringBuilder num = new StringBuilder();
        for (int i = 0; i < numeric.length(); i++) {
            char ch = numeric.charAt(i);
            if (Character.isDigit(ch) || ch == '.') num.append(ch);
            else break;
        }
        String[] parts = num.toString().split("\\.");
        try {
            major = Integer.parseInt(parts[0]);
            if (parts.length > 1) minor = Integer.parseInt(parts[1]);
        } catch (NumberFormatException ignored) {
        }
        caps.glVersionMajor = major;
        caps.glVersionMinor = minor;

        if (es) {
            caps.GL_ES_VERSION_2_0 = major >= 2;
            caps.GL_ES_VERSION_3_0 = major >= 3;
            caps.GL_ES_VERSION_3_1 = major >= 3 && minor >= 1;
            caps.GL_ES_VERSION_3_2 = major >= 3 && minor >= 2;
            caps.OpenGL11 = true;
            caps.OpenGL20 = major >= 2;
            caps.OpenGL30 = major >= 3;
        } else {
            caps.OpenGL11 = true;
            caps.OpenGL12 = major > 1 || minor >= 2;
            caps.OpenGL13 = major > 1 || minor >= 3;
            caps.OpenGL14 = major > 1 || minor >= 4;
            caps.OpenGL15 = major > 1 || minor >= 5;
            caps.OpenGL20 = major >= 2;
            caps.OpenGL21 = major > 2 || minor >= 1;
            caps.OpenGL30 = major >= 3;
            caps.OpenGL31 = major > 3 || minor >= 1;
            caps.OpenGL32 = major > 3 || minor >= 2;
            caps.OpenGL33 = major > 3 || minor >= 3;
            caps.OpenGL40 = major >= 4;
            caps.OpenGL41 = major > 4 || minor >= 1;
            caps.OpenGL42 = major > 4 || minor >= 2;
            caps.OpenGL43 = major > 4 || minor >= 3;
            caps.OpenGL44 = major > 4 || minor >= 4;
            caps.OpenGL45 = major > 4 || minor >= 5;
            caps.OpenGL46 = major > 4 || minor >= 6;
        }

        capabilities = caps;
        return caps;
    }

    public static GLCapabilities getCapabilities() {
        return capabilities;
    }

    // --- 供 GL11 等复用的 native 入口（按名字在 native 侧惰性解析） ---

    static native String nglGetString(int name);
    static native void nglGetIntegerv(int name, long outAddr);
    static native void nglGetFloatv(int name, long outAddr);

    public static void glGetIntegerv(int name, IntBuffer params) {
        nglGetIntegerv(name, params == null ? 0L : org.lwjgl.system.MemoryUtil.memAddress(params));
    }

    public static void glGetIntegerv(int name, int[] params) {
        long addr = org.lwjgl.system.MemoryUtil.nmemAlloc((params == null ? 0 : params.length) * 4L);
        try {
            nglGetIntegerv(name, addr);
            if (params != null) for (int i = 0; i < params.length; i++) params[i] = org.lwjgl.system.MemoryUtil.memGetInt(addr + i * 4L);
        } finally {
            org.lwjgl.system.MemoryUtil.memFree(addr);
        }
    }

    public static void glGetFloatv(int name, FloatBuffer params) {
        nglGetFloatv(name, params == null ? 0L : org.lwjgl.system.MemoryUtil.memAddress(params));
    }

    public static String glGetString(int name) {
        return nglGetString(name);
    }
}
