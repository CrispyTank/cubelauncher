/*
 * GLFWKeyCallback.java — CubeLauncher 自研 LWJGL3 兼容层
 */
package org.lwjgl.glfw;

public class GLFWKeyCallback implements GLFWKeyCallbackI {

    private final GLFWKeyCallbackI delegate;

    public GLFWKeyCallback(GLFWKeyCallbackI delegate) {
        this.delegate = delegate;
    }

    public static GLFWKeyCallback create(GLFWKeyCallbackI delegate) {
        return new GLFWKeyCallback(delegate);
    }

    @Override
    public void invoke(long window, int key, int scancode, int action, int mods) {
        if (delegate != null) delegate.invoke(window, key, scancode, action, mods);
    }

    public GLFWKeyCallback set(long window) {
        return GLFW.glfwSetKeyCallback(window, this);
    }

    public void free() {
        // 槽位由 GLFW 统一管理
    }

    static void dispatch(long window, int key, int action, int mods) {
        GLFWKeyCallback cb = GLFW.keyCallback;
        if (cb != null) {
            try {
                cb.invoke(window, key, 0, action, mods);
            } catch (Throwable ignored) {
            }
        }
    }
}
