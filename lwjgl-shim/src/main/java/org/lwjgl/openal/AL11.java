/*
 * AL11.java — CubeLauncher 自研 LWJGL3 兼容层（org.lwjgl.openal.AL11）
 * 骨架。
 */
package org.lwjgl.openal;

import java.nio.IntBuffer;

public final class AL11 {

    private AL11() {
    }

    public static final int AL_UNPACK_BLOCK_ALIGNMENT = 0x100C;

    public static void alSourcePlayv(IntBuffer sources) { throw new UnsupportedOperationException("AL11.alSourcePlayv"); }
    public static void alSourcePausev(IntBuffer sources) { throw new UnsupportedOperationException("AL11.alSourcePausev"); }
    public static void alSourceStopv(IntBuffer sources) { throw new UnsupportedOperationException("AL11.alSourceStopv"); }
}
