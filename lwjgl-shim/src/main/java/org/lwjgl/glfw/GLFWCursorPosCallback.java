/*
 * GLFWCursorPosCallback.java — CubeLauncher 自研 LWJGL3 兼容层
 */
package org.lwjgl.glfw;

public class GLFWCursorPosCallback implements GLFWCursorPosCallbackI {

    private final GLFWCursorPosCallbackI delegate;

    public GLFWCursorPosCallback(GLFWCursorPosCallbackI delegate) {
        this.delegate = delegate;
    }

    public static GLFWCursorPosCallback create(GLFWCursorPosCallbackI delegate) {
        return new GLFWCursorPosCallback(delegate);
    }

    @Override
    public void invoke(long window, double xpos, double ypos) {
        if (delegate != null) delegate.invoke(window, xpos, ypos);
    }

    public GLFWCursorPosCallback set(long window) {
        return GLFW.glfwSetCursorPosCallback(window, this);
    }

    public void free() {
    }

    static void dispatch(long window, double x, double y) {
        GLFWCursorPosCallback cb = GLFW.cursorPosCallback;
        if (cb != null) {
            try {
                cb.invoke(window, x, y);
            } catch (Throwable ignored) {
            }
        }
    }
}
