/*
 * STBVorbis.java — CubeLauncher 自研 LWJGL3 兼容层（org.lwjgl.stb.STBVorbis）
 * 骨架。
 */
package org.lwjgl.stb;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

public final class STBVorbis {

    private STBVorbis() {
    }

    public static long stb_vorbis_open_memory(ByteBuffer data, IntBuffer error, IntBuffer channels, IntBuffer sample_rate) {
        throw new UnsupportedOperationException("STBVorbis.stb_vorbis_open_memory");
    }

    public static void stb_vorbis_close(long vorbis) {
        throw new UnsupportedOperationException("STBVorbis.stb_vorbis_close");
    }

    public static int stb_vorbis_get_samples(long vorbis, IntBuffer channels, ByteBuffer samples) {
        throw new UnsupportedOperationException("STBVorbis.stb_vorbis_get_samples");
    }
}
