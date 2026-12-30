/*
 * GL20.java — CubeLauncher 自研 LWJGL3 兼容层（org.lwjgl.opengl.GL20）
 */
package org.lwjgl.opengl;

import org.lwjgl.system.Loader;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

public final class GL20 {

    static {
        Loader.load();
    }

    private GL20() {
    }

    public static final int GL_FRAGMENT_SHADER = 0x8B30;
    public static final int GL_VERTEX_SHADER = 0x8B31;

    public static final int GL_SHADER_TYPE = 0x8B4F;
    public static final int GL_FLOAT_VEC2 = 0x8B50;
    public static final int GL_FLOAT_VEC3 = 0x8B51;
    public static final int GL_FLOAT_VEC4 = 0x8B52;
    public static final int GL_INT_VEC2 = 0x8B53;
    public static final int GL_INT_VEC3 = 0x8B54;
    public static final int GL_INT_VEC4 = 0x8B55;
    public static final int GL_BOOL = 0x8B56;
    public static final int GL_BOOL_VEC2 = 0x8B57;
    public static final int GL_BOOL_VEC3 = 0x8B58;
    public static final int GL_BOOL_VEC4 = 0x8B59;
    public static final int GL_FLOAT_MAT2 = 0x8B5A;
    public static final int GL_FLOAT_MAT3 = 0x8B5B;
    public static final int GL_FLOAT_MAT4 = 0x8B5C;
    public static final int GL_SAMPLER_2D = 0x8B5E;
    public static final int GL_SAMPLER_CUBE = 0x8B60;

    public static final int GL_COMPILE_STATUS = 0x8B81;
    public static final int GL_LINK_STATUS = 0x8B82;
    public static final int GL_INFO_LOG_LENGTH = 0x8B84;
    public static final int GL_ATTACHED_SHADERS = 0x8B85;
    public static final int GL_ACTIVE_UNIFORMS = 0x8B86;
    public static final int GL_ACTIVE_UNIFORM_MAX_LENGTH = 0x8B87;
    public static final int GL_ACTIVE_ATTRIBUTES = 0x8B89;
    public static final int GL_ACTIVE_ATTRIBUTE_MAX_LENGTH = 0x8B8A;
    public static final int GL_CURRENT_PROGRAM = 0x8B8D;

    public static final int GL_VERTEX_ATTRIB_ARRAY_ENABLED = 0x8622;
    public static final int GL_VERTEX_ATTRIB_ARRAY_SIZE = 0x8623;
    public static final int GL_VERTEX_ATTRIB_ARRAY_STRIDE = 0x8624;
    public static final int GL_VERTEX_ATTRIB_ARRAY_TYPE = 0x8625;
    public static final int GL_VERTEX_ATTRIB_ARRAY_NORMALIZED = 0x886A;
    public static final int GL_VERTEX_ATTRIB_ARRAY_POINTER = 0x8645;

    public static final int GL_ARRAY_BUFFER = 0x8892;
    public static final int GL_ELEMENT_ARRAY_BUFFER = 0x8893;
    public static final int GL_ARRAY_BUFFER_BINDING = 0x8894;
    public static final int GL_ELEMENT_ARRAY_BUFFER_BINDING = 0x8895;
    public static final int GL_BUFFER_SIZE = 0x8764;
    public static final int GL_BUFFER_USAGE = 0x8765;

    public static final int GL_STREAM_DRAW = 0x88E0;
    public static final int GL_STATIC_DRAW = 0x88E4;
    public static final int GL_DYNAMIC_DRAW = 0x88E8;

    // --- native ---

    public static native int nglCreateShader(int type);
    public static native void nglShaderSource(int shader, long sourceAddr, int length);
    public static native void nglCompileShader(int shader);
    public static native int nglGetShaderi(int shader, int pname);
    public static native String nglGetShaderInfoLog(int shader);
    public static native int nglCreateProgram();
    public static native void nglAttachShader(int program, int shader);
    public static native void nglLinkProgram(int program);
    public static native int nglGetProgrami(int program, int pname);
    public static native String nglGetProgramInfoLog(int program);
    public static native void nglUseProgram(int program);
    public static native void nglDeleteShader(int shader);
    public static native void nglDeleteProgram(int program);
    public static native int nglGetUniformLocation(int program, long nameAddr);
    public static native void nglUniform1i(int location, int v0);
    public static native void nglUniform1f(int location, float v0);
    public static native void nglUniform2f(int location, float v0, float v1);
    public static native void nglUniform3f(int location, float v0, float v1, float v2);
    public static native void nglUniform4f(int location, float v0, float v1, float v2, float v3);
    public static native void nglUniformMatrix4fv(int location, int count, boolean transpose, long valueAddr);
    public static native int nglGetAttribLocation(int program, long nameAddr);
    public static native void nglBindAttribLocation(int program, int index, long nameAddr);
    public static native void nglGenBuffers(int n, long buffersAddr);
    public static native void nglBindBuffer(int target, int buffer);
    public static native void nglBufferData(int target, long size, long dataAddr, int usage);
    public static native void nglDeleteBuffers(int n, long buffersAddr);
    public static native void nglEnableVertexAttribArray(int index);
    public static native void nglVertexAttribPointer(int index, int size, int type, boolean normalized, int stride, long pointerAddr);

    // --- 包装 ---

    public static int glCreateShader(int type) { return nglCreateShader(type); }

    public static void glShaderSource(int shader, CharSequence source) {
        long addr = MemoryUtil.memAllocUTF8(source == null ? "" : source);
        try {
            nglShaderSource(shader, addr, MemoryUtil.strlen(addr));
        } finally {
            MemoryUtil.memFree(addr);
        }
    }

    public static void glShaderSource(int shader, ByteBuffer source) {
        nglShaderSource(shader, source == null ? 0L : MemoryUtil.memAddress(source), source == null ? 0 : source.remaining());
    }

    public static void glCompileShader(int shader) { nglCompileShader(shader); }

    public static int glGetShaderi(int shader, int pname) { return nglGetShaderi(shader, pname); }

    public static String glGetShaderInfoLog(int shader) { return nglGetShaderInfoLog(shader); }

    public static void glGetShaderInfoLog(int shader, IntBuffer length, ByteBuffer info) {
        String log = nglGetShaderInfoLog(shader);
        if (info != null) {
            byte[] bytes = log.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            int n = Math.min(bytes.length, info.remaining());
            info.put(bytes, 0, n);
            if (length != null && length.remaining() > 0) length.put(n);
        }
    }

    public static int glCreateProgram() { return nglCreateProgram(); }
    public static void glAttachShader(int program, int shader) { nglAttachShader(program, shader); }
    public static void glLinkProgram(int program) { nglLinkProgram(program); }
    public static int glGetProgrami(int program, int pname) { return nglGetProgrami(program, pname); }

    public static String glGetProgramInfoLog(int program) { return nglGetProgramInfoLog(program); }

    public static void glGetProgramInfoLog(int program, IntBuffer length, ByteBuffer info) {
        String log = nglGetProgramInfoLog(program);
        if (info != null) {
            byte[] bytes = log.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            int n = Math.min(bytes.length, info.remaining());
            info.put(bytes, 0, n);
            if (length != null && length.remaining() > 0) length.put(n);
        }
    }

    public static void glUseProgram(int program) { nglUseProgram(program); }
    public static void glDeleteShader(int shader) { nglDeleteShader(shader); }
    public static void glDeleteProgram(int program) { nglDeleteProgram(program); }

    public static int glGetUniformLocation(int program, CharSequence name) {
        long addr = MemoryUtil.memAllocUTF8(name == null ? "" : name);
        try {
            return nglGetUniformLocation(program, addr);
        } finally {
            MemoryUtil.memFree(addr);
        }
    }

    public static void glUniform1i(int location, int v0) { nglUniform1i(location, v0); }
    public static void glUniform1f(int location, float v0) { nglUniform1f(location, v0); }
    public static void glUniform2f(int location, float v0, float v1) { nglUniform2f(location, v0, v1); }
    public static void glUniform3f(int location, float v0, float v1, float v2) { nglUniform3f(location, v0, v1, v2); }
    public static void glUniform4f(int location, float v0, float v1, float v2, float v3) { nglUniform4f(location, v0, v1, v2, v3); }

    public static void glUniformMatrix4fv(int location, int count, boolean transpose, FloatBuffer value) {
        nglUniformMatrix4fv(location, count, transpose, value == null ? 0L : MemoryUtil.memAddress(value));
    }

    public static void glUniformMatrix4fv(int location, int count, boolean transpose, float[] value) {
        long addr = MemoryUtil.nmemAlloc(count * 16L * 4L);
        try {
            FloatBuffer fb = MemoryUtil.memFloatBuffer(addr, count * 16);
            fb.put(value, 0, Math.min(value.length, count * 16));
            nglUniformMatrix4fv(location, count, transpose, addr);
        } finally {
            MemoryUtil.memFree(addr);
        }
    }

    public static int glGetAttribLocation(int program, CharSequence name) {
        long addr = MemoryUtil.memAllocUTF8(name == null ? "" : name);
        try {
            return nglGetAttribLocation(program, addr);
        } finally {
            MemoryUtil.memFree(addr);
        }
    }

    public static void glBindAttribLocation(int program, int index, CharSequence name) {
        long addr = MemoryUtil.memAllocUTF8(name == null ? "" : name);
        try {
            nglBindAttribLocation(program, index, addr);
        } finally {
            MemoryUtil.memFree(addr);
        }
    }

    public static void glGenBuffers(int n, IntBuffer buffers) {
        nglGenBuffers(n, buffers == null ? 0L : MemoryUtil.memAddress(buffers));
    }

    public static void glBindBuffer(int target, int buffer) { nglBindBuffer(target, buffer); }

    public static void glBufferData(int target, long size, ByteBuffer data, int usage) {
        nglBufferData(target, size, data == null ? 0L : MemoryUtil.memAddress(data), usage);
    }

    public static void glBufferData(int target, long size, long dataAddr, int usage) {
        nglBufferData(target, size, dataAddr, usage);
    }

    public static void glDeleteBuffers(int n, IntBuffer buffers) {
        nglDeleteBuffers(n, buffers == null ? 0L : MemoryUtil.memAddress(buffers));
    }

    public static void glEnableVertexAttribArray(int index) { nglEnableVertexAttribArray(index); }

    public static void glVertexAttribPointer(int index, int size, int type, boolean normalized, int stride, FloatBuffer pointer) {
        nglVertexAttribPointer(index, size, type, normalized, stride, pointer == null ? 0L : MemoryUtil.memAddress(pointer));
    }

    public static void glVertexAttribPointer(int index, int size, int type, boolean normalized, int stride, long pointerAddr) {
        nglVertexAttribPointer(index, size, type, normalized, stride, pointerAddr);
    }
}
