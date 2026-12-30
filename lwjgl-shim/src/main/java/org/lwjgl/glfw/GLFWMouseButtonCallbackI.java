/*
 * GLFWMouseButtonCallbackI.java — CubeLauncher 自研 LWJGL3 兼容层
 */
package org.lwjgl.glfw;

public interface GLFWMouseButtonCallbackI {
    void invoke(long window, int button, int action, int mods);
}
