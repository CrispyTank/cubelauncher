/*
 * MemoryStack.java — CubeLauncher 自研 LWJGL3 兼容层（org.lwjgl.system.MemoryStack）
 *
 * 最小可用实现：固定容量堆外缓冲 + 栈水位。未覆盖的复杂重载抛
 * UnsupportedOperationException，类结构与方法名对齐 LWJGL 3.3，便于后续补齐。
 */
package org.lwjgl.system;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.LongBuffer;

public final class MemoryStack {

    private static final ThreadLocal<MemoryStack> THREAD_LOCAL = new ThreadLocal<>();

    private final long base;
    private final int capacity;
    private int water;
    private MemoryStack parent;

    public MemoryStack(int capacity) {
        this.capacity = capacity;
        this.base = MemoryUtil.nmemAlloc(capacity);
        if (base == 0) throw new OutOfMemoryError("MemoryStack alloc(" + capacity + ") failed");
        this.water = 0;
    }

    public static MemoryStack stackPush() {
        MemoryStack current = THREAD_LOCAL.get();
        MemoryStack child = new MemoryStack(64 * 1024);
        child.parent = current;
        THREAD_LOCAL.set(child);
        return child;
    }

    public void stackPop() {
        MemoryUtil.memFree(base);
        THREAD_LOCAL.set(parent);
    }

    public long nMalloc(long size) {
        return ncalloc(size, 1);
    }

    public long ncalloc(long size, int alignment) {
        int align = Math.max(8, alignment);
        int addr = (water + align - 1) & ~(align - 1);
        if (addr + size > capacity) {
            throw new OutOfMemoryError("MemoryStack overflow: need " + size + " at water " + water);
        }
        long p = base + addr;
        MemoryUtil.memSetMemory(p, size, (byte) 0);
        water = addr + (int) size;
        return p;
    }

    public void nfree(long address) {
        // 栈帧统一回收，单块不归还。
    }

    public ByteBuffer malloc(int size) {
        return MemoryUtil.memByteBuffer(nMalloc(size), size);
    }

    public IntBuffer mallocInts(int count) {
        return MemoryUtil.memIntBuffer(nMalloc(count * 4L), count);
    }

    public FloatBuffer mallocFloats(int count) {
        return MemoryUtil.memFloatBuffer(nMalloc(count * 4L), count);
    }

    public LongBuffer mallocPointers(int count) {
        return MemoryUtil.memLongBuffer(nMalloc(count * 8L), count);
    }

    public IntBuffer ints(int... values) {
        IntBuffer b = mallocInts(values.length);
        b.put(values);
        b.rewind();
        return b;
    }

    public FloatBuffer floats(float... values) {
        FloatBuffer b = mallocFloats(values.length);
        b.put(values);
        b.rewind();
        return b;
    }

    public LongBuffer pointers(long... values) {
        LongBuffer b = mallocPointers(values.length);
        b.put(values);
        b.rewind();
        return b;
    }

    public int getCapacity() { return capacity; }
}
