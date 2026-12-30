/*
 * MemoryUtil.java — CubeLauncher 自研 LWJGL3 兼容层（org.lwjgl.system.MemoryUtil）
 *
 * 签名对齐 LWJGL 3.3.x。堆外分配走 native（libcubelwjgl.so），字段读写用
 * sun.misc.Unsafe，缓冲区包装由 JNI NewDirectByteBuffer 构造。
 *
 * 本文件为 CubeLauncher 自研实现，未使用任何 PojavLauncher / PojavLib 代码。
 */
package org.lwjgl.system;

import java.lang.reflect.Field;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.DoubleBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.nio.ShortBuffer;
import sun.misc.Unsafe;

/**
 * 内存工具。仅实现 Minecraft 1.20.1 客户端链路用到的子集；未覆盖的方法保留
 * 真实 LWJGL 的方法名，便于后续补齐。
 */
public final class MemoryUtil {

    public static final int PAGE_SIZE = 4096;

    private static final Unsafe U;
    private static final long ADDRESS_FIELD_OFFSET;

    static {
        try {
            Field f = Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            U = (Unsafe) f.get(null);
            // 不调 setAccessible：objectFieldOffset 不做模块开放检查，Unsafe 直接读字段。
            Field addr = java.nio.Buffer.class.getDeclaredField("address");
            ADDRESS_FIELD_OFFSET = U.objectFieldOffset(addr);
        } catch (Exception e) {
            throw new RuntimeException("MemoryUtil init failed", e);
        }
        // 触发 native 库加载（与 GLFW / GL 共用 libcubelwjgl.so）
        Loader.load();
    }

    private MemoryUtil() {
    }

    // ------------------------------------------------------------------
    // native 分配 / 释放
    // ------------------------------------------------------------------

    /** 分配 size 字节堆外内存，返回地址；size <= 0 返回 0。 */
    public static native long nmemAlloc(long size);

    /** 释放 nmemAlloc 返回的地址；address == 0 直接返回。 */
    public static native void nmemFree(long address);

    /** JNI 侧 NewDirectByteBuffer 包装；Java 侧不直接暴露。 */
    static native ByteBuffer nmemByteBuffer(long address, int capacity);

    /** 读取以 NUL 结尾的 C 字符串（UTF-8）。length < 0 表示读到 NUL。 */
    static native String nmemString(long address, int length, boolean ascii);

    public static long memAlloc(long size) {
        return nmemAlloc(size);
    }

    public static long memAlloc(int size) {
        return nmemAlloc(size);
    }

    public static void memFree(long address) {
        nmemFree(address);
    }

    public static ByteBuffer memAllocByteBuffer(int capacity) {
        long addr = nmemAlloc(capacity);
        if (addr == 0) throw new OutOfMemoryError("memAllocByteBuffer(" + capacity + ") failed");
        return memByteBuffer(addr, capacity);
    }

    public static IntBuffer memAllocIntBuffer(int count) {
        long addr = nmemAlloc(count * 4L);
        if (addr == 0) throw new OutOfMemoryError("memAllocIntBuffer(" + count + ") failed");
        return memIntBuffer(addr, count);
    }

    public static FloatBuffer memAllocFloatBuffer(int count) {
        long addr = nmemAlloc(count * 4L);
        if (addr == 0) throw new OutOfMemoryError("memAllocFloatBuffer(" + count + ") failed");
        return memFloatBuffer(addr, count);
    }

    public static LongBuffer memAllocLongBuffer(int count) {
        long addr = nmemAlloc(count * 8L);
        if (addr == 0) throw new OutOfMemoryError("memAllocLongBuffer(" + count + ") failed");
        return memLongBuffer(addr, count);
    }

    // ------------------------------------------------------------------
    // 缓冲区地址 / 包装
    // ------------------------------------------------------------------

    public static long memAddress(Buffer buffer) {
        if (buffer == null) return 0L;
        if (!buffer.isDirect()) {
            throw new IllegalArgumentException("memAddress: buffer is not direct");
        }
        return U.getLong(buffer, ADDRESS_FIELD_OFFSET);
    }

    public static long memAddress(ByteBuffer buffer) {
        return memAddress((Buffer) buffer);
    }

    public static long memAddress(IntBuffer buffer) {
        return memAddress((Buffer) buffer);
    }

    public static long memAddress(FloatBuffer buffer) {
        return memAddress((Buffer) buffer);
    }

    public static long memAddress(ShortBuffer buffer) {
        return memAddress((Buffer) buffer);
    }

    public static long memAddress(DoubleBuffer buffer) {
        return memAddress((Buffer) buffer);
    }

    public static long memAddress(LongBuffer buffer) {
        return memAddress((Buffer) buffer);
    }

    public static ByteBuffer memByteBuffer(long address, int capacity) {
        if (address == 0) return null;
        ByteBuffer b = nmemByteBuffer(address, capacity);
        b.order(ByteOrder.nativeOrder());
        return b;
    }

    public static ByteBuffer memByteBufferDirect(ByteBuffer buffer) {
        return buffer;
    }

    public static ShortBuffer memShortBuffer(long address, int capacity) {
        if (address == 0) return null;
        return memByteBuffer(address, capacity * 2).order(ByteOrder.nativeOrder()).asShortBuffer();
    }

    public static IntBuffer memIntBuffer(long address, int capacity) {
        if (address == 0) return null;
        return memByteBuffer(address, capacity * 4).order(ByteOrder.nativeOrder()).asIntBuffer();
    }

    public static FloatBuffer memFloatBuffer(long address, int capacity) {
        if (address == 0) return null;
        return memByteBuffer(address, capacity * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }

    public static DoubleBuffer memDoubleBuffer(long address, int capacity) {
        if (address == 0) return null;
        return memByteBuffer(address, capacity * 8).order(ByteOrder.nativeOrder()).asDoubleBuffer();
    }

    public static LongBuffer memLongBuffer(long address, int capacity) {
        if (address == 0) return null;
        return memByteBuffer(address, capacity * 8).order(ByteOrder.nativeOrder()).asLongBuffer();
    }

    // ------------------------------------------------------------------
    // 单字段读写（本机字节序）
    // ------------------------------------------------------------------

    public static byte memGetByte(long address) { return U.getByte(address); }
    public static short memGetShort(long address) { return U.getShort(address); }
    public static int memGetInt(long address) { return U.getInt(address); }
    public static long memGetLong(long address) { return U.getLong(address); }
    public static float memGetFloat(long address) { return U.getFloat(address); }
    public static double memGetDouble(long address) { return U.getDouble(address); }

    public static void memPutByte(long address, byte value) { U.putByte(address, value); }
    public static void memPutShort(long address, short value) { U.putShort(address, value); }
    public static void memPutInt(long address, int value) { U.putInt(address, value); }
    public static void memPutLong(long address, long value) { U.putLong(address, value); }
    public static void memPutFloat(long address, float value) { U.putFloat(address, value); }
    public static void memPutDouble(long address, double value) { U.putDouble(address, value); }

    // ------------------------------------------------------------------
    // 批量
    // ------------------------------------------------------------------

    public static void memSetMemory(long dest, long count, byte value) {
        U.setMemory(dest, count, value);
    }

    public static void memCopy(long src, long dest, long count) {
        U.copyMemory(src, dest, count);
    }

    public static void memCopy(ByteBuffer src, ByteBuffer dest, int count) {
        memCopy(memAddress(src), memAddress(dest), count);
    }

    // ------------------------------------------------------------------
    // C 字符串
    // ------------------------------------------------------------------

    public static String memUTF8(long address) {
        return nmemString(address, -1, false);
    }

    public static String memUTF8(long address, int length) {
        return nmemString(address, length, false);
    }

    public static String memASCII(long address) {
        return nmemString(address, -1, true);
    }

    public static String memASCII(long address, int length) {
        return nmemString(address, length, true);
    }

    /** 写 NUL 结尾 UTF-8 串到堆外内存（返回分配的地址，调用方 memFree）。 */
    public static long memAllocUTF8(CharSequence text) {
        byte[] bytes = text == null ? new byte[0] : text.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        long addr = nmemAlloc(bytes.length + 1);
        if (addr == 0) throw new OutOfMemoryError("memAllocUTF8 failed");
        for (int i = 0; i < bytes.length; i++) U.putByte(addr + i, bytes[i]);
        U.putByte(addr + bytes.length, (byte) 0);
        return addr;
    }

    public static long memAllocUTF8(CharSequence text, int bufferSize) {
        return memAllocUTF8(text);
    }

    /** 写 NUL 结尾 ASCII 串。 */
    public static long memAllocASCII(CharSequence text) {
        byte[] bytes = text == null ? new byte[0] : text.toString().getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        long addr = nmemAlloc(bytes.length + 1);
        if (addr == 0) throw new OutOfMemoryError("memAllocASCII failed");
        for (int i = 0; i < bytes.length; i++) U.putByte(addr + i, bytes[i]);
        U.putByte(addr + bytes.length, (byte) 0);
        return addr;
    }

    public static int strlen(long address) {
        if (address == 0) return 0;
        int n = 0;
        while (U.getByte(address + n) != 0) n++;
        return n;
    }

    /** 本机字节序（LWJGL 兼容入口）。 */
    public static ByteOrder getByteOrder() {
        return ByteOrder.nativeOrder();
    }
}
