/*
 * Callbacks.java — CubeLauncher 自研 LWJGL3 兼容层
 * 聚合入口：等价 LWJGL 的 org.lwjgl.glfw.Callbacks，v1 仅转发到 GLFW 静态 setter。
 */
package org.lwjgl.glfw;

public final class Callbacks {

    private Callbacks() {
    }

    public static GLFWErrorCallback glfwSetErrorCallback(GLFWErrorCallbackI callback) {
        return GLFW.glfwSetErrorCallback(callback == null ? null : new GLFWErrorCallback(callback));
    }

    public static GLFWKeyCallback glfwSetKeyCallback(long window, GLFWKeyCallbackI callback) {
        return GLFW.glfwSetKeyCallback(window, callback == null ? null : new GLFWKeyCallback(callback));
    }

    public static GLFWMouseButtonCallback glfwSetMouseButtonCallback(long window, GLFWMouseButtonCallbackI callback) {
        return GLFW.glfwSetMouseButtonCallback(window, callback == null ? null : new GLFWMouseButtonCallback(callback));
    }

    public static GLFWCursorPosCallback glfwSetCursorPosCallback(long window, GLFWCursorPosCallbackI callback) {
        return GLFW.glfwSetCursorPosCallback(window, callback == null ? null : new GLFWCursorPosCallback(callback));
    }
}
