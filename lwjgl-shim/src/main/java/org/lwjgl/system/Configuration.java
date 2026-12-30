/*
 * Configuration.java — CubeLauncher 自研 LWJGL3 兼容层（org.lwjgl.system.Configuration）
 * 骨架：保留 LWJGL 同名配置项常量与读取入口；具体行为在后续版本补齐。
 */
package org.lwjgl.system;

public final class Configuration {

    public static final String DEBUG = "org.lwjgl.debug";
    public static final String DEBUG_FUNCTIONS = "org.lwjgl.debug.functions";
    public static final String CHECK_JNI = "org.lwjgl.check.jni";
    public static final String DISABLE_CHECKS = "org.lwjgl.disableChecks";
    public static final String DISABLE_FUNCTION_CHECKS = "org.lwjgl.disableFunctionChecks";
    public static final String MEMORY_DEFAULT_SIZE = "org.lwjgl.memory.defaultSize";
    public static final String STACK_SIZE = "org.lwjgl.stack.size";
    public static final String NO_STD_STACK = "org.lwjgl.stack.std.disable";
    public static final String LIBNAME_GLFW = "org.lwjgl.glfw.libname";
    public static final String LIBNAME_OPENGL = "org.lwjgl.opengl.libname";
    public static final String LIBNAME_OPENAL = "org.lwjgl.openal.libname";
    public static final String OPENAL_EXPLICIT_UPDATE = "org.lwjgl.openal.explicitUpdate";

    private Configuration() {
    }

    public static String get(String key) {
        return System.getProperty(key, System.getenv(key));
    }

    public static boolean getBoolean(String key, boolean defaultValue) {
        String v = get(key);
        if (v == null) return defaultValue;
        return Boolean.parseBoolean(v.trim());
    }

    public static int getInt(String key, int defaultValue) {
        String v = get(key);
        if (v == null) return defaultValue;
        try { return Integer.parseInt(v.trim()); } catch (NumberFormatException e) { return defaultValue; }
    }
}
