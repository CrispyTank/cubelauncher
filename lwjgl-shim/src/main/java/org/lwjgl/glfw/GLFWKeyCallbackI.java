/*
 * GLFWKeyCallbackI.java — CubeLauncher 自研 LWJGL3 兼容层
 */
package org.lwjgl.glfw;

public interface GLFWKeyCallbackI {
    void invoke(long window, int key, int scancode, int action, int mods);
}
