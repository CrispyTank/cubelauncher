/*
 * GL32.java — CubeLauncher 自研 LWJGL3 兼容层（org.lwjgl.opengl.GL32）
 */
package org.lwjgl.opengl;

public final class GL32 {

    private GL32() {
    }

    public static final int GL_GEOMETRY_SHADER = 0x8DD9;
    public static final int GL_PROGRAM_POINT_SIZE = 0x8642;
    public static final int GL_MAX_GEOMETRY_TEXTURE_OUTPUT_SIZE = 0x8DA7;
    public static final int GL_MAX_GEOMETRY_OUTPUT_VERTICES = 0x8DE0;
    public static final int GL_MAX_GEOMETRY_TOTAL_OUTPUT_COMPONENTS = 0x8DE1;
    public static final int GL_LINES_ADJACENCY = 0x000A;
    public static final int GL_LINE_STRIP_ADJACENCY = 0x000B;
    public static final int GL_TRIANGLES_ADJACENCY = 0x000C;
    public static final int GL_TRIANGLE_STRIP_ADJACENCY = 0x000D;
}
