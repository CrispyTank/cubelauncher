/*
 * GL11.java — CubeLauncher 自研 LWJGL3 兼容层（org.lwjgl.opengl.GL11）
 * 常量覆盖常用子集；函数经 native 胶水惰性解析平台层 GL 符号。
 */
package org.lwjgl.opengl;

import org.lwjgl.system.Loader;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

public final class GL11 {

    static {
        Loader.load();
    }

    private GL11() {
    }

    // --- 清除位 ---
    public static final int GL_DEPTH_BUFFER_BIT = 0x00000100;
    public static final int GL_STENCIL_BUFFER_BIT = 0x00000400;
    public static final int GL_COLOR_BUFFER_BIT = 0x00004000;

    public static final int GL_FALSE = 0;
    public static final int GL_TRUE = 1;

    // --- 图元 ---
    public static final int GL_POINTS = 0x0000;
    public static final int GL_LINES = 0x0001;
    public static final int GL_LINE_LOOP = 0x0002;
    public static final int GL_LINE_STRIP = 0x0003;
    public static final int GL_TRIANGLES = 0x0004;
    public static final int GL_TRIANGLE_STRIP = 0x0005;
    public static final int GL_TRIANGLE_FAN = 0x0006;
    public static final int GL_QUADS = 0x0007;
    public static final int GL_QUAD_STRIP = 0x0008;
    public static final int GL_POLYGON = 0x0009;

    // --- 深度 / 比较 ---
    public static final int GL_NEVER = 0x0200;
    public static final int GL_LESS = 0x0201;
    public static final int GL_EQUAL = 0x0202;
    public static final int GL_LEQUAL = 0x0203;
    public static final int GL_GREATER = 0x0204;
    public static final int GL_NOTEQUAL = 0x0205;
    public static final int GL_GEQUAL = 0x0206;
    public static final int GL_ALWAYS = 0x0207;

    // --- 混合因子 ---
    public static final int GL_ZERO = 0;
    public static final int GL_ONE = 1;
    public static final int GL_SRC_COLOR = 0x0300;
    public static final int GL_ONE_MINUS_SRC_COLOR = 0x0301;
    public static final int GL_SRC_ALPHA = 0x0302;
    public static final int GL_ONE_MINUS_SRC_ALPHA = 0x0303;
    public static final int GL_DST_ALPHA = 0x0304;
    public static final int GL_ONE_MINUS_DST_ALPHA = 0x0305;
    public static final int GL_DST_COLOR = 0x0306;
    public static final int GL_ONE_MINUS_DST_COLOR = 0x0307;
    public static final int GL_SRC_ALPHA_SATURATE = 0x0308;
    public static final int GL_CONSTANT_COLOR = 0x8001;
    public static final int GL_ONE_MINUS_CONSTANT_COLOR = 0x8002;
    public static final int GL_CONSTANT_ALPHA = 0x8003;
    public static final int GL_ONE_MINUS_CONSTANT_ALPHA = 0x8004;

    public static final int GL_FRONT = 0x0404;
    public static final int GL_BACK = 0x0405;
    public static final int GL_FRONT_AND_BACK = 0x0408;

    // --- 纹理 ---
    public static final int GL_TEXTURE_2D = 0x0DE1;
    public static final int GL_TEXTURE_WIDTH = 0x1000;
    public static final int GL_TEXTURE_HEIGHT = 0x1001;
    public static final int GL_TEXTURE_INTERNAL_FORMAT = 0x1003;
    public static final int GL_TEXTURE_BORDER = 0x1005;
    public static final int GL_TEXTURE_MAG_FILTER = 0x2800;
    public static final int GL_TEXTURE_MIN_FILTER = 0x2801;
    public static final int GL_TEXTURE_WRAP_S = 0x2802;
    public static final int GL_TEXTURE_WRAP_T = 0x2803;
    public static final int GL_TEXTURE_RED_SIZE = 0x805C;
    public static final int GL_TEXTURE_GREEN_SIZE = 0x805D;
    public static final int GL_TEXTURE_BLUE_SIZE = 0x805E;
    public static final int GL_TEXTURE_ALPHA_SIZE = 0x805F;

    public static final int GL_NEAREST = 0x2600;
    public static final int GL_LINEAR = 0x2601;
    public static final int GL_NEAREST_MIPMAP_NEAREST = 0x2700;
    public static final int GL_LINEAR_MIPMAP_NEAREST = 0x2701;
    public static final int GL_NEAREST_MIPMAP_LINEAR = 0x2702;
    public static final int GL_LINEAR_MIPMAP_LINEAR = 0x2703;

    public static final int GL_CLAMP = 0x2900;
    public static final int GL_REPEAT = 0x2901;
    public static final int GL_CLAMP_TO_EDGE = 0x812F;
    public static final int GL_MIRRORED_REPEAT = 0x8370;

    // --- 格式 / 类型 ---
    public static final int GL_ALPHA = 0x1906;
    public static final int GL_RGB = 0x1907;
    public static final int GL_RGBA = 0x1908;
    public static final int GL_LUMINANCE = 0x1909;
    public static final int GL_LUMINANCE_ALPHA = 0x190A;
    public static final int GL_DEPTH_COMPONENT = 0x1902;
    public static final int GL_STENCIL_INDEX = 0x1901;
    public static final int GL_RGB8 = 0x8051;
    public static final int GL_RGBA8 = 0x805B;
    public static final int GL_DEPTH_COMPONENT16 = 0x81A5;
    public static final int GL_DEPTH_COMPONENT24 = 0x81A6;

    public static final int GL_BYTE = 0x1400;
    public static final int GL_UNSIGNED_BYTE = 0x1401;
    public static final int GL_SHORT = 0x1402;
    public static final int GL_UNSIGNED_SHORT = 0x1403;
    public static final int GL_INT = 0x1404;
    public static final int GL_UNSIGNED_INT = 0x1405;
    public static final int GL_FLOAT = 0x1406;
    public static final int GL_DOUBLE = 0x140A;
    public static final int GL_UNSIGNED_SHORT_5_6_5 = 0x8363;
    public static final int GL_UNSIGNED_SHORT_4_4_4_4 = 0x8033;
    public static final int GL_UNSIGNED_SHORT_5_5_5_1 = 0x8034;

    // --- 矩阵模式 ---
    public static final int GL_MODELVIEW = 0x1700;
    public static final int GL_PROJECTION = 0x1701;
    public static final int GL_TEXTURE = 0x1702;
    public static final int GL_MODELVIEW_MATRIX = 0x0BA6;
    public static final int GL_PROJECTION_MATRIX = 0x0BA7;
    public static final int GL_TEXTURE_MATRIX = 0x0BA8;

    // --- 字符串 ---
    public static final int GL_VENDOR = 0x1F00;
    public static final int GL_RENDERER = 0x1F01;
    public static final int GL_VERSION = 0x1F02;
    public static final int GL_EXTENSIONS = 0x1F03;
    public static final int GL_SHADING_LANGUAGE_VERSION = 0x8B8C;

    // --- 能力开关 ---
    public static final int GL_BLEND = 0x0BE2;
    public static final int GL_DEPTH_TEST = 0x0B71;
    public static final int GL_SCISSOR_TEST = 0x0C11;
    public static final int GL_CULL_FACE = 0x0B44;
    public static final int GL_STENCIL_TEST = 0x0B90;
    public static final int GL_ALPHA_TEST = 0x0BC0;
    public static final int GL_DITHER = 0x0BD0;
    public static final int GL_TEXTURE_2D_CAP = 0x0DE1;
    public static final int GL_LINE_SMOOTH = 0x0B20;
    public static final int GL_POINT_SMOOTH = 0x0B10;
    public static final int GL_NORMALIZE = 0x0BA0;

    public static final int GL_TEXTURE0 = 0x84C0;
    public static final int GL_TEXTURE1 = 0x84C1;
    public static final int GL_TEXTURE2 = 0x84C2;

    // --- 缓冲遮罩 ---
    public static final int GL_COLOR = 0x1800;
    public static final int GL_DEPTH = 0x1801;
    public static final int GL_STENCIL = 0x1802;

    public static final int GL_KEEP = 0x1E00;
    public static final int GL_REPLACE = 0x1E01;
    public static final int GL_INCR = 0x1E02;
    public static final int GL_DECR = 0x1E03;

    public static final int GL_LINE_WIDTH = 0x0B21;
    public static final int GL_MAX_TEXTURE_SIZE = 0x0D33;
    public static final int GL_MAX_TEXTURE_UNITS = 0x8DF9;
    public static final int GL_PACK_ALIGNMENT = 0x0D05;
    public static final int GL_UNPACK_ALIGNMENT = 0x0CF5;

    public static final int GL_SMOOTH = 0x1D01;
    public static final int GL_FLAT = 0x1D00;

    // --- 错误码 ---
    public static final int GL_NO_ERROR = 0;
    public static final int GL_INVALID_ENUM = 0x0500;
    public static final int GL_INVALID_VALUE = 0x0501;
    public static final int GL_INVALID_OPERATION = 0x0502;
    public static final int GL_STACK_OVERFLOW = 0x0503;
    public static final int GL_STACK_UNDERFLOW = 0x0504;
    public static final int GL_OUT_OF_MEMORY = 0x0505;

    // ==================================================================
    // native 方法
    // ==================================================================

    public static native void nglClear(int mask);
    public static native void nglClearColor(float red, float green, float blue, float alpha);
    public static native void nglClearDepth(double depth);
    public static native void nglClearDepthf(float depth);
    public static native void nglViewport(int x, int y, int width, int height);
    public static native void nglScissor(int x, int y, int width, int height);
    public static native void nglEnable(int cap);
    public static native void nglDisable(int cap);
    public static native void nglBlendFunc(int sfactor, int dfactor);
    public static native void nglBlendFuncSeparate(int sfactorRGB, int dfactorRGB, int sfactorAlpha, int dfactorAlpha);
    public static native void nglDepthFunc(int func);
    public static native void nglDepthMask(boolean flag);
    public static native void nglMatrixMode(int mode);
    public static native void nglLoadIdentity();
    public static native void nglPushMatrix();
    public static native void nglPopMatrix();
    public static native void nglTranslatef(float x, float y, float z);
    public static native void nglRotatef(float angle, float x, float y, float z);
    public static native void nglScalef(float x, float y, float z);
    public static native void nglOrtho(double left, double right, double bottom, double top, double zNear, double zFar);
    public static native void nglFrustum(double left, double right, double bottom, double top, double zNear, double zFar);
    public static native void nglBegin(int mode);
    public static native void nglEnd();
    public static native void nglVertex2f(float x, float y);
    public static native void nglVertex3f(float x, float y, float z);
    public static native void nglColor3f(float red, float green, float blue);
    public static native void nglColor4f(float red, float green, float blue, float alpha);
    public static native void nglTexCoord2f(float s, float t);
    public static native void nglNormal3f(float nx, float ny, float nz);
    public static native void nglReadPixels(int x, int y, int width, int height, int format, int type, long pixelsAddr);
    public static native String nglGetString(int name);
    public static native int nglGetError();
    public static native void nglGetIntegerv(int name, long outAddr);
    public static native void nglGetFloatv(int name, long outAddr);
    public static native void nglFinish();
    public static native void nglFlush();
    public static native void nglLineWidth(float width);
    public static native void nglGenTextures(int n, long texturesAddr);
    public static native void nglDeleteTextures(int n, long texturesAddr);
    public static native void nglBindTexture(int target, int texture);
    public static native void nglTexImage2D(int target, int level, int internalformat, int width, int height, int border, int format, int type, long pixelsAddr);
    public static native void nglTexParameteri(int target, int pname, int param);
    public static native void nglTexParameterf(int target, int pname, float param);
    public static native void nglPixelStorei(int pname, int param);
    public static native void nglDrawArrays(int mode, int first, int count);
    public static native void nglDrawElements(int mode, int count, int type, long indicesAddr);

    // ==================================================================
    // 包装方法
    // ==================================================================

    public static void glClear(int mask) { nglClear(mask); }
    public static void glClearColor(float red, float green, float blue, float alpha) { nglClearColor(red, green, blue, alpha); }
    public static void glClearDepth(double depth) { nglClearDepth(depth); }
    public static void glClearDepthf(float depth) { nglClearDepthf(depth); }
    public static void glViewport(int x, int y, int width, int height) { nglViewport(x, y, width, height); }
    public static void glScissor(int x, int y, int width, int height) { nglScissor(x, y, width, height); }
    public static void glEnable(int cap) { nglEnable(cap); }
    public static void glDisable(int cap) { nglDisable(cap); }
    public static void glBlendFunc(int sfactor, int dfactor) { nglBlendFunc(sfactor, dfactor); }
    public static void glBlendFuncSeparate(int sfactorRGB, int dfactorRGB, int sfactorAlpha, int dfactorAlpha) {
        nglBlendFuncSeparate(sfactorRGB, dfactorRGB, sfactorAlpha, dfactorAlpha);
    }
    public static void glDepthFunc(int func) { nglDepthFunc(func); }
    public static void glDepthMask(boolean flag) { nglDepthMask(flag); }
    public static void glMatrixMode(int mode) { nglMatrixMode(mode); }
    public static void glLoadIdentity() { nglLoadIdentity(); }
    public static void glPushMatrix() { nglPushMatrix(); }
    public static void glPopMatrix() { nglPopMatrix(); }
    public static void glTranslatef(float x, float y, float z) { nglTranslatef(x, y, z); }
    public static void glRotatef(float angle, float x, float y, float z) { nglRotatef(angle, x, y, z); }
    public static void glScalef(float x, float y, float z) { nglScalef(x, y, z); }
    public static void glOrtho(double left, double right, double bottom, double top, double zNear, double zFar) {
        nglOrtho(left, right, bottom, top, zNear, zFar);
    }
    public static void glFrustum(double left, double right, double bottom, double top, double zNear, double zFar) {
        nglFrustum(left, right, bottom, top, zNear, zFar);
    }
    public static void glBegin(int mode) { nglBegin(mode); }
    public static void glEnd() { nglEnd(); }
    public static void glVertex2f(float x, float y) { nglVertex2f(x, y); }
    public static void glVertex3f(float x, float y, float z) { nglVertex3f(x, y, z); }
    public static void glColor3f(float red, float green, float blue) { nglColor3f(red, green, blue); }
    public static void glColor4f(float red, float green, float blue, float alpha) { nglColor4f(red, green, blue, alpha); }
    public static void glTexCoord2f(float s, float t) { nglTexCoord2f(s, t); }
    public static void glNormal3f(float nx, float ny, float nz) { nglNormal3f(nx, ny, nz); }

    public static void glReadPixels(int x, int y, int width, int height, int format, int type, ByteBuffer pixels) {
        nglReadPixels(x, y, width, height, format, type, pixels == null ? 0L : MemoryUtil.memAddress(pixels));
    }

    public static void glReadPixels(int x, int y, int width, int height, int format, int type, long pixelsAddr) {
        nglReadPixels(x, y, width, height, format, type, pixelsAddr);
    }

    public static String glGetString(int name) { return nglGetString(name); }
    public static int glGetError() { return nglGetError(); }

    public static void glGetIntegerv(int name, IntBuffer params) {
        nglGetIntegerv(name, params == null ? 0L : MemoryUtil.memAddress(params));
    }

    public static void glGetIntegerv(int name, int[] params) {
        long addr = MemoryUtil.nmemAlloc((params == null ? 0 : params.length) * 4L);
        try {
            nglGetIntegerv(name, addr);
            if (params != null) for (int i = 0; i < params.length; i++) params[i] = MemoryUtil.memGetInt(addr + i * 4L);
        } finally {
            MemoryUtil.memFree(addr);
        }
    }

    public static void glGetFloatv(int name, FloatBuffer params) {
        nglGetFloatv(name, params == null ? 0L : MemoryUtil.memAddress(params));
    }

    public static void glFinish() { nglFinish(); }
    public static void glFlush() { nglFlush(); }
    public static void glLineWidth(float width) { nglLineWidth(width); }

    public static void glGenTextures(int n, IntBuffer textures) {
        nglGenTextures(n, textures == null ? 0L : MemoryUtil.memAddress(textures));
    }

    public static void glDeleteTextures(int n, IntBuffer textures) {
        nglDeleteTextures(n, textures == null ? 0L : MemoryUtil.memAddress(textures));
    }

    public static void glBindTexture(int target, int texture) { nglBindTexture(target, texture); }

    public static void glTexImage2D(int target, int level, int internalformat, int width, int height, int border,
                                    int format, int type, ByteBuffer pixels) {
        nglTexImage2D(target, level, internalformat, width, height, border, format, type,
                pixels == null ? 0L : MemoryUtil.memAddress(pixels));
    }

    public static void glTexParameteri(int target, int pname, int param) { nglTexParameteri(target, pname, param); }
    public static void glTexParameterf(int target, int pname, float param) { nglTexParameterf(target, pname, param); }
    public static void glPixelStorei(int pname, int param) { nglPixelStorei(pname, param); }
    public static void glDrawArrays(int mode, int first, int count) { nglDrawArrays(mode, first, count); }

    public static void glDrawElements(int mode, int count, int type, ByteBuffer indices) {
        nglDrawElements(mode, count, type, indices == null ? 0L : MemoryUtil.memAddress(indices));
    }

    public static void glDrawElements(int mode, int count, int type, long indicesAddr) {
        nglDrawElements(mode, count, type, indicesAddr);
    }
}
