package com.cubelauncher.android;

import java.io.File;

/**
 * 原生 JVM 桥接（libcubejvm.so）。
 *
 * <p>手机上没法像桌面那样 exec 一个 java 进程：Android 的 bionic 加载器和 JRE 的
 * 依赖搜索路径对不上。这里走「预加载 jre/lib/*.so → dlopen libjvm.so → JNI_CreateJavaVM」
 * 的路子，把下载来的 Android 版 JRE 拉在应用进程里。</p>
 *
 * <p>当前只做到「JVM 能起来、能跑 Java 代码」，并且提供 {@link #probe(File)} 自检；
 * Minecraft 客户端的图形层（LWJGL3 → GLES）另见 docs/手机运行层.md。</p>
 */
public final class AndroidJvm {

    private static boolean loaded;
    private static String loadError = "";

    static {
        try {
            System.loadLibrary("cubejvm");
            loaded = true;
        } catch (Throwable t) {
            loadError = t.toString();
        }
    }

    private AndroidJvm() {
    }

    public static boolean available() {
        return loaded;
    }

    public static String loadError() {
        return loadError;
    }

    /** 预加载 JRE 的 .so，返回加载数量（负数表示失败）。 */
    public static native int nativePreload(String jreDir);

    /** 创建 JVM 并返回 "java.version / os.arch / java.vm.name" 探针结果。 */
    public static native String nativeProbe(String jreDir, String tmpDir, int maxHeapMb);

    /**
     * 建（或复用）用于跑图形层的 JVM：classpath 由 Java 侧算好（shim jar + 演示 jar），
     * nativesDir 是应用自己的 nativeLibraryDir。返回 "" 表示成功。
     */
    public static native String nativeEnsureVm(String jreDir, String tmpDir, String classpath,
                                               String nativesDir, int maxHeapMb, String logFile);

    /** 在新 JVM 里执行 mainClass.main(args)，返回 "" 表示正常返回。 */
    public static native String nativeRunMain(String mainClass, String[] args);

    /** 从 Android Surface 拿 ANativeWindow*（已 acquire，窗口销毁时由平台层 release）。 */
    public static native long nativeWindowFromSurface(android.view.Surface surface);

    /** 还 ANativeWindow 的引用（图形层退出后调用）。 */
    public static native void nativeWindowRelease(long handle);

    public static native int nativeShutdown();

    /**
     * 自检：JRE 是否装了、.so 能不能加载、JVM 能不能起来。
     * 任何一步失败都在返回值里说明是哪一步，不返回「成功」糊弄。
     */
    public static String probe(File gameDir, int maxHeapMb) {
        if (!loaded) {
            return "原生库加载失败：" + loadError;
        }
        File jre = AndroidJre.runtimeDir(gameDir);
        if (AndroidJre.javaExecutable(gameDir) == null) {
            return "还没有 Java 运行时，先在设置页点「下载 Java 运行时」";
        }
        int n;
        try {
            n = nativePreload(jre.getAbsolutePath());
        } catch (Throwable t) {
            return "预加载 .so 异常：" + t;
        }
        if (n <= 0) {
            return "预加载 .so 失败（" + n + "），检查 " + jre.getAbsolutePath() + "/lib";
        }
        File tmp = new File(gameDir, "tmp");
        if (!tmp.isDirectory() && !tmp.mkdirs()) {
            return "无法创建临时目录：" + tmp;
        }
        String r;
        try {
            r = nativeProbe(jre.getAbsolutePath(), tmp.getAbsolutePath(), maxHeapMb);
        } catch (Throwable t) {
            return "创建 JVM 异常：" + t;
        }
        return r;
    }
}
