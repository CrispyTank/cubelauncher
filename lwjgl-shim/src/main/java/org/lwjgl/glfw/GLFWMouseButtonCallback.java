/*
 * GLFWMouseButtonCallback.java — CubeLauncher 自研 LWJGL3 兼容层
 */
package org.lwjgl.glfw;

public class GLFWMouseButtonCallback implements GLFWMouseButtonCallbackI {

    private final GLFWMouseButtonCallbackI delegate;

    public GLFWMouseButtonCallback(GLFWMouseButtonCallbackI delegate) {
        this.delegate = delegate;
    }

    public static GLFWMouseButtonCallback create(GLFWMouseButtonCallbackI delegate) {
        return new GLFWMouseButtonCallback(delegate);
    }

    @Override
    public void invoke(long window, int button, int action, int mods) {
        if (delegate != null) delegate.invoke(window, button, action, mods);
    }

    public GLFWMouseButtonCallback set(long window) {
        return GLFW.glfwSetMouseButtonCallback(window, this);
    }

    public void free() {
    }

    static void dispatch(long window, int button, int action, int mods) {
        GLFWMouseButtonCallback cb = GLFW.mouseButtonCallback;
        if (cb != null) {
            try {
                cb.invoke(window, button, action, mods);
            } catch (Throwable ignored) {
            }
        }
    }
}
