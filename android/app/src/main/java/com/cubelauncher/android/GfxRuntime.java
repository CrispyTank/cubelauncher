package com.cubelauncher.android;

import android.content.Context;
import android.view.Surface;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;

/**
 * 图形层运行入口（第 2 块：GL4ES + 自写 GLFW/EGL 桩 + 自写 LWJGL3 兼容层）。
 *
 * <p>三件事：把 assets 里的 {@code lwjgl-cube.jar}（org.lwjgl.* 最小实现）与
 * {@code gfxdemo.jar}（GfxDemo）释放到 {@code <游戏目录>/gfx/}；用 libcubejvm.so 在应用进程里
 * 建（复用）JVM；在新 JVM 里跑 GfxDemo。GfxDemo 的输出会重定向到 {@code gfx/vm-out.log}，
 * 这里按运行前后文件偏移抓回增量，原样展示——不编造成绩。</p>
 */
public final class GfxRuntime {

    public static final String SHIM_JAR = "lwjgl-cube.jar";
    public static final String DEMO_JAR = "gfxdemo.jar";
    public static final String DEMO_CLASS = "com.cubelauncher.gfx.GfxDemo";

    private GfxRuntime() {
    }

    public static File dir(File gameDir) {
        File d = new File(gameDir, "gfx");
        if (!d.isDirectory() && !d.mkdirs()) {
            throw new IllegalStateException("无法创建目录 " + d);
        }
        return d;
    }

    /** 把两个 jar 从 assets 释放出来（内容有变化才重写）。返回 classpath 字符串。 */
    public static String prepare(Context ctx, File gameDir) throws IOException {
        File d = dir(gameDir);
        File shim = new File(d, SHIM_JAR);
        File demo = new File(d, DEMO_JAR);
        copyAsset(ctx, SHIM_JAR, shim);
        copyAsset(ctx, DEMO_JAR, demo);
        return shim.getAbsolutePath() + File.pathSeparatorChar + demo.getAbsolutePath();
    }

    private static void copyAsset(Context ctx, String name, File dst) throws IOException {
        InputStream in = ctx.getAssets().open(name);
        long assetLen = in.available();
        if (dst.isFile() && dst.length() > 0 && (assetLen <= 0 || dst.length() == assetLen)) {
            in.close();
            return;
        }
        File tmp = new File(dst.getParentFile(), dst.getName() + ".tmp");
        OutputStream out = new FileOutputStream(tmp);
        try {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            try { in.close(); } catch (IOException ignored) { }
            try { out.close(); } catch (IOException ignored) { }
        }
        if (dst.exists() && !dst.delete()) throw new IOException("无法覆盖 " + dst);
        if (!tmp.renameTo(dst)) throw new IOException("无法改名 " + tmp + " -> " + dst);
    }

    /** 结果：成功与否 + 终端输出（GfxDemo 的 stdout）。 */
    public static final class Result {
        public final boolean ok;
        public final String message;
        public final String output;

        Result(boolean ok, String message, String output) {
            this.ok = ok;
            this.message = message;
            this.output = output;
        }
    }

    private static File logFile(File gameDir) {
        return new File(dir(gameDir), "vm-out.log");
    }

    /** 建/复用 JVM。返回 "" 表示可用，否则是失败原因。 */
    public static String ensureVm(Context ctx, File gameDir, int heapMb) {
        if (!AndroidJvm.available()) {
            return "原生库加载失败：" + AndroidJvm.loadError();
        }
        File jre = AndroidJre.runtimeDir(gameDir);
        if (AndroidJre.javaExecutable(gameDir) == null) {
            return "还没有 Java 运行时，先在设置页点「下载 Java 运行时」";
        }
        File tmp = new File(gameDir, "tmp");
        if (!tmp.isDirectory() && !tmp.mkdirs()) return "无法创建临时目录：" + tmp;
        String cp;
        try {
            cp = prepare(ctx, gameDir);
        } catch (IOException e) {
            return "释放图形层 jar 失败：" + e.getMessage();
        }
        String nativeDir = ctx.getApplicationInfo().nativeLibraryDir;
        try {
            return AndroidJvm.nativeEnsureVm(jre.getAbsolutePath(), tmp.getAbsolutePath(), cp,
                    nativeDir, heapMb, logFile(gameDir).getAbsolutePath());
        } catch (Throwable t) {
            return "创建 JVM 异常：" + t;
        }
    }

    /** 在无 Surface 的情况下跑 pbuffer 自检（设置页按钮用）。 */
    public static Result runPbufferSelfTest(Context ctx, File gameDir, int heapMb) {
        String vm = ensureVm(ctx, gameDir, heapMb);
        if (!vm.isEmpty()) return new Result(false, vm, "");
        return runWithArgs(gameDir, new String[]{"pbuffer:320,240"});
    }

    /** 把一帧一帧画到 Surface 上（图形演示页用）。 */
    public static Result runOnSurface(Context ctx, File gameDir, int heapMb, Surface surface,
                                      int width, int height) {
        long handle = AndroidJvm.nativeWindowFromSurface(surface);
        if (handle == 0) return new Result(false, "拿不到 ANativeWindow（Surface 未就绪）", "");
        String vm = ensureVm(ctx, gameDir, heapMb);
        if (!vm.isEmpty()) {
            AndroidJvm.nativeWindowRelease(handle);
            return new Result(false, vm, "");
        }
        try {
            return runWithArgs(gameDir, new String[]{"handle:" + handle + "," + width + "," + height});
        } finally {
            AndroidJvm.nativeWindowRelease(handle);
        }
    }

    private static Result runWithArgs(File gameDir, String[] args) {
        File log = logFile(gameDir);
        long from = log.isFile() ? log.length() : 0;
        String err;
        try {
            err = AndroidJvm.nativeRunMain(DEMO_CLASS, args);
        } catch (Throwable t) {
            return new Result(false, "调用 main 异常：" + t, "");
        }
        String out = readFrom(log, from);
        boolean ok = err.isEmpty() && out.contains("GFXDEMO PASS");
        String msg = err.isEmpty() ? (ok ? "GFXDEMO PASS" : "GfxDemo 已返回，但没有 PASS 行") : err;
        return new Result(ok, msg, out);
    }

    private static String readFrom(File f, long offset) {
        if (!f.isFile()) return "";
        try {
            RandomAccessFile raf = new RandomAccessFile(f, "r");
            try {
                long len = raf.length();
                if (len <= offset) return "";
                raf.seek(offset);
                ByteArrayOutputStream bo = new ByteArrayOutputStream((int) Math.min(len - offset, 1 << 20));
                byte[] buf = new byte[8192];
                int n;
                long left = len - offset;
                while (left > 0 && (n = raf.read(buf, 0, (int) Math.min(buf.length, left))) > 0) {
                    bo.write(buf, 0, n);
                    left -= n;
                }
                return bo.toString("UTF-8");
            } finally {
                raf.close();
            }
        } catch (IOException e) {
            return "读取日志失败：" + e.getMessage();
        }
    }

    /** 直接读整个日志文件（界面展示用）。 */
    public static String tailLog(File gameDir, int maxChars) {
        File log = logFile(gameDir);
        if (!log.isFile()) return "";
        try {
            FileInputStream in = new FileInputStream(log);
            try {
                long len = log.length();
                long skip = Math.max(0, len - maxChars);
                long skipped = 0;
                while (skipped < skip) {
                    long s = in.skip(skip - skipped);
                    if (s <= 0) break;
                    skipped += s;
                }
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                return bo.toString("UTF-8");
            } finally {
                in.close();
            }
        } catch (IOException e) {
            return "读取日志失败：" + e.getMessage();
        }
    }
}
