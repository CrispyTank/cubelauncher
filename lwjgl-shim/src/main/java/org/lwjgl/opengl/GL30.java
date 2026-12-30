/*
 * GL30.java — CubeLauncher 自研 LWJGL3 兼容层（org.lwjgl.opengl.GL30）
 */
package org.lwjgl.opengl;

import org.lwjgl.system.Loader;
import org.lwjgl.system.MemoryUtil;

import java.nio.IntBuffer;

public final class GL30 {

    static {
        Loader.load();
    }

    private GL30() {
    }

    public static final int GL_FRAMEBUFFER = 0x8D40;
    public static final int GL_READ_FRAMEBUFFER = 0x8CA8;
    public static final int GL_DRAW_FRAMEBUFFER = 0x8CA9;
    public static final int GL_RENDERBUFFER = 0x8D41;
    public static final int GL_FRAMEBUFFER_BINDING = 0x8CA6;
    public static final int GL_DRAW_FRAMEBUFFER_BINDING = 0x8CA6;
    public static final int GL_READ_FRAMEBUFFER_BINDING = 0x8CA7;
    public static final int GL_RENDERBUFFER_BINDING = 0x8CA7;
    public static final int GL_FRAMEBUFFER_COMPLETE = 0x8CD5;
    public static final int GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE = 0x8CD0;
    public static final int GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME = 0x8CD1;
    public static final int GL_COLOR_ATTACHMENT0 = 0x8CE0;
    public static final int GL_DEPTH_ATTACHMENT = 0x8D00;
    public static final int GL_STENCIL_ATTACHMENT = 0x8D20;
    public static final int GL_DEPTH_STENCIL_ATTACHMENT = 0x821A;
    public static final int GL_DEPTH_STENCIL = 0x84F9;
    public static final int GL_UNSIGNED_INT_24_8 = 0x84FA;
    public static final int GL_DEPTH24_STENCIL8 = 0x88F0;
    public static final int GL_RGBA16F = 0x881A;
    public static final int GL_RGB16F = 0x881B;
    public static final int GL_HALF_FLOAT = 0x140B;
    public static final int GL_VERTEX_ARRAY_BINDING = 0x85B5;
    public static final int GL_MAX_FRAMEBUFFER_WIDTH = 0x8D21;
    public static final int GL_MAX_FRAMEBUFFER_HEIGHT = 0x8D22;
    public static final int GL_MAX_FRAMEBUFFER_ATTACHMENTS = 0x8CDF;

    // --- native ---

    public static native void nglGenVertexArrays(int n, long arraysAddr);
    public static native void nglBindVertexArray(int array);
    public static native void nglDeleteVertexArrays(int n, long arraysAddr);

    // --- 包装 ---

    public static void glGenVertexArrays(int n, IntBuffer arrays) {
        nglGenVertexArrays(n, arrays == null ? 0L : MemoryUtil.memAddress(arrays));
    }

    public static void glBindVertexArray(int array) { nglBindVertexArray(array); }

    public static void glDeleteVertexArrays(int n, IntBuffer arrays) {
        nglDeleteVertexArrays(n, arrays == null ? 0L : MemoryUtil.memAddress(arrays));
    }
}
