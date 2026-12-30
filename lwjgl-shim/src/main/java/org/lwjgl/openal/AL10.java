/*
 * AL10.java — CubeLauncher 自研 LWJGL3 兼容层（org.lwjgl.openal.AL10）
 * 骨架：方法保留 LWJGL 签名，未接入前抛 UnsupportedOperationException。
 */
package org.lwjgl.openal;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

public final class AL10 {

    private AL10() {
    }

    public static void alGenSources(IntBuffer sources) { throw new UnsupportedOperationException("AL10.alGenSources"); }
    public static void alDeleteSources(IntBuffer sources) { throw new UnsupportedOperationException("AL10.alDeleteSources"); }
    public static void alSourcePlay(int source) { throw new UnsupportedOperationException("AL10.alSourcePlay"); }
    public static void alSourcePause(int source) { throw new UnsupportedOperationException("AL10.alSourcePause"); }
    public static void alSourceStop(int source) { throw new UnsupportedOperationException("AL10.alSourceStop"); }
    public static void alSourceRewind(int source) { throw new UnsupportedOperationException("AL10.alSourceRewind"); }
    public static void alGenBuffers(IntBuffer buffers) { throw new UnsupportedOperationException("AL10.alGenBuffers"); }
    public static void alDeleteBuffers(IntBuffer buffers) { throw new UnsupportedOperationException("AL10.alDeleteBuffers"); }
    public static void alBufferData(int buffer, int format, ByteBuffer data, int freq) { throw new UnsupportedOperationException("AL10.alBufferData"); }
    public static void alSourcei(int source, int param, int value) { throw new UnsupportedOperationException("AL10.alSourcei"); }
    public static int alGetError() { throw new UnsupportedOperationException("AL10.alGetError"); }
}
