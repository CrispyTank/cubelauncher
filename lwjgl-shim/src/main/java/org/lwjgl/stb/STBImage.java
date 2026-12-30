/*
 * STBImage.java — CubeLauncher 自研 LWJGL3 兼容层（org.lwjgl.stb.STBImage）
 * 骨架：stb 图片解码在后续版本接入；类与方法名保留 LWJGL 签名。
 */
package org.lwjgl.stb;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

public final class STBImage {

    private STBImage() {
    }

    public static final int STB_default = 0;
    public static final int STB_true = 1;
    public static final int STB_false = 0;
    public static final int STB_rgba = 4;
    public static final int STB_rgb = 3;

    public static ByteBuffer stbi_load(ByteBuffer file_path, IntBuffer x, IntBuffer y, IntBuffer channels_in_file, int desired_channels) {
        throw new UnsupportedOperationException("STBImage.stbi_load");
    }

    public static ByteBuffer stbi_load_from_memory(ByteBuffer buffer, IntBuffer x, IntBuffer y, IntBuffer channels_in_file, int desired_channels) {
        throw new UnsupportedOperationException("STBImage.stbi_load_from_memory");
    }

    public static void stbi_image_free(ByteBuffer pixels) {
        throw new UnsupportedOperationException("STBImage.stbi_image_free");
    }

    public static String stbi_failure_reason() {
        throw new UnsupportedOperationException("STBImage.stbi_failure_reason");
    }
}
