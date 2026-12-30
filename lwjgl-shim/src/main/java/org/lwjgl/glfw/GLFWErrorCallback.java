/*
 * GLFWErrorCallback.java — CubeLauncher 自研 LWJGL3 兼容层
 * 最小可用实现：保存 Java 回调引用，set() 安装到 GLFW 静态槽位；free() 清空。
 * native 异常不转发到 Java 栈，仅保证不崩。
 */
package org.lwjgl.glfw;

import org.lwjgl.system.MemoryUtil;

public class GLFWErrorCallback implements GLFWErrorCallbackI {

    private final GLFWErrorCallbackI delegate;

    public GLFWErrorCallback(GLFWErrorCallbackI delegate) {
        this.delegate = delegate;
    }

    public static GLFWErrorCallback create() {
        return new GLFWErrorCallback(null);
    }

    public static GLFWErrorCallback create(GLFWErrorCallbackI delegate) {
        return new GLFWErrorCallback(delegate);
    }

    @Override
    public void invoke(int error, long description) {
        if (delegate != null) delegate.invoke(error, description);
    }

    /** 安装为全局错误回调；返回上一个回调。 */
    public GLFWErrorCallback set() {
        return GLFW.glfwSetErrorCallback(this);
    }

    public void free() {
        GLFW.glfwSetErrorCallback(null);
    }

    /** 供 native 派发：description 为 UTF-8 堆外地址。 */
    static void dispatch(int error, long description) {
        GLFWErrorCallback cb = GLFW.errorCallback;
        if (cb != null) {
            try {
                cb.invoke(error, description);
            } catch (Throwable ignored) {
                // 回调内异常不允许穿透到 native 轮询线程
            }
        }
    }

    /** 把描述地址转成 String（供上层调用）。 */
    public static String getDescription(long description) {
        return MemoryUtil.memUTF8(description);
    }
}
