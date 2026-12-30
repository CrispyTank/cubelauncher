/*
 * PointerBuffer.java — CubeLauncher 自研 LWJGL3 兼容层（org.lwjgl.PointerBuffer）
 * 最小可用实现：堆内 long[] 支撑，get/put/position/limit/remaining 语义对齐 LWJGL。
 * 注意：本实现不持有堆外内存；需要传给 native 的指针数组请用 MemoryUtil 堆外分配。
 */
package org.lwjgl;

import java.nio.ByteBuffer;
import java.nio.LongBuffer;

public final class PointerBuffer {

    private final long[] data;
    private int position;
    private int limit;

    public PointerBuffer(int capacity) {
        this.data = new long[capacity];
        this.limit = capacity;
    }

    private PointerBuffer(long[] data, int position, int limit) {
        this.data = data;
        this.position = position;
        this.limit = limit;
    }

    public static PointerBuffer allocateDirect(int capacity) {
        ByteBuffer bb = ByteBuffer.allocateDirect(capacity * 8);
        bb.order(java.nio.ByteOrder.nativeOrder());
        LongBuffer lb = bb.asLongBuffer();
        PointerBuffer pb = new PointerBuffer(capacity);
        for (int i = 0; i < capacity; i++) pb.data[i] = lb.get(i);
        return pb;
    }

    public int capacity() { return data.length; }
    public int position() { return position; }
    public PointerBuffer position(int p) { this.position = p; return this; }
    public int limit() { return limit; }
    public PointerBuffer limit(int l) { this.limit = l; return this; }
    public int remaining() { return limit - position; }
    public boolean hasRemaining() { return remaining() > 0; }

    public long get() { return data[position++]; }
    public long get(int index) { return data[index]; }
    public PointerBuffer put(long value) { data[position++] = value; return this; }
    public PointerBuffer put(int index, long value) { data[index] = value; return this; }

    public PointerBuffer get(long[] dst, int offset, int length) {
        System.arraycopy(data, position, dst, offset, length);
        position += length;
        return this;
    }

    public PointerBuffer put(PointerBuffer src) {
        System.arraycopy(src.data, src.position, data, position, src.remaining());
        position += src.remaining();
        return this;
    }

    public long[] array() { return data; }

    public LongBuffer longBuffer() {
        LongBuffer lb = java.nio.ByteBuffer.allocateDirect(data.length * 8)
                .order(java.nio.ByteOrder.nativeOrder()).asLongBuffer();
        for (long v : data) lb.put(v);
        lb.rewind();
        return lb;
    }

    public PointerBuffer slice() {
        return new PointerBuffer(data, position, limit);
    }
}
