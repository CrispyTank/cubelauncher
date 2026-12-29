package com.cubelauncher.android;

import com.cubelauncher.core.Http;
import com.cubelauncher.core.ProgressListener;

import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream;

import android.os.Build;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

/**
 * 手机端 Java 运行时（JRE 17 for Android）：自动按 CPU 架构下载并解压到
 * {@code <游戏目录>/runtime/jre17/}。
 *
 * <p>运行时来自 PojavLauncher 的 android-openjdk-build-multiarch（GPLv2 + Classpath Exception），
 * 只在用户点击时下载，不随 APK 分发；许可与归属见发布包 docs/LICENSES 与 THIRD_PARTY_NOTICES。</p>
 */
public final class AndroidJre {

    public static final String VERSION = "17";
    private static final String BASE =
            "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/";

    private AndroidJre() {
    }

    /** 当前设备主 ABI，映射到 Pojav 的构建产物。 */
    public static String abi() {
        String[] abis = Build.SUPPORTED_ABIS;
        String a = abis != null && abis.length > 0 ? abis[0] : "arm64-v8a";
        if (a.startsWith("arm64")) return "arm64";
        if (a.startsWith("armeabi")) return "arm";
        if (a.startsWith("x86_64")) return "x86_64";
        if (a.startsWith("x86")) return "x86";
        return "arm64";
    }

    public static String url() {
        String abi = abi();
        if ("arm64".equals(abi)) {
            return BASE + "jre17-ca01427/jre17-arm64-20220817-release.tar.xz";
        }
        if ("arm".equals(abi)) {
            return BASE + "jre17-ec28559/jre17-arm-20210914-release.tar.xz";
        }
        if ("x86_64".equals(abi)) {
            return BASE + "jre17-ec28559/jre17-x86_64-20210825-release.tar.xz";
        }
        return BASE + "jre17-ec28559/jre17-x86-20220225-release.tar.xz";
    }

    public static File runtimeDir(File gameDir) {
        return new File(new File(gameDir, "runtime"), "jre" + VERSION);
    }

    /** 已安装好的 java 可执行文件；未安装返回 null。 */
    public static File javaExecutable(File gameDir) {
        File java = new File(runtimeDir(gameDir), "bin/java");
        return java.isFile() ? java : null;
    }

    /** 下载 + 解压，返回 java 可执行文件。已存在则直接复用。 */
    public static File install(File gameDir, ProgressListener listener) throws IOException {
        File java = javaExecutable(gameDir);
        if (java != null) {
            if (listener != null) listener.onLog("Java " + VERSION + " 运行时已存在：" + java);
            return java;
        }
        File dir = runtimeDir(gameDir);
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
            throw new IOException("无法创建运行时目录：" + dir);
        }
        File tar = new File(dir.getParentFile(), "jre" + VERSION + "-" + abi() + ".tar.xz");
        if (!tar.isFile() || tar.length() < 1024 * 1024) {
            if (listener != null) listener.onLog("下载 Java " + VERSION + " 运行时（" + abi() + "）：" + url());
            Http.download(url(), tar, null, -1, listener, "JRE " + VERSION);
        }
        if (listener != null) listener.onLog("解压 Java 运行时 → " + dir);
        extractTarXz(tar, dir);
        java = javaExecutable(gameDir);
        if (java == null) throw new IOException("解压后未找到 bin/java，压缩包结构可能变了");
        if (!java.setExecutable(true, false) && listener != null) {
            listener.onLog("警告：无法给 java 设置可执行权限，可能需要手动 chmod");
        }
        File bin = new File(dir, "bin");
        File[] tools = bin.listFiles();
        if (tools != null) {
            for (File f : tools) f.setExecutable(true, false);
        }
        if (listener != null) listener.onLog("Java " + VERSION + " 就绪：" + java + "（" + (tools == null ? 0 : tools.length) + " 个可执行文件）");
        return java;
    }

    /** 解压 tar.xz，去掉压缩包最外层的单一目录，其余按相对路径落盘（带路径穿越校验）。 */
    private static void extractTarXz(File tar, File dir) throws IOException {
        String root = dir.getCanonicalPath();
        InputStream fin = new BufferedInputStream(new java.io.FileInputStream(tar), 1 << 16);
        TarArchiveInputStream tin = new TarArchiveInputStream(new XZCompressorInputStream(fin));
        try {
            TarArchiveEntry e;
            while ((e = tin.getNextTarEntry()) != null) {
                String name = e.getName().replace('\\', '/');
                int slash = name.indexOf('/');
                if (slash < 0) continue;                  // 顶层目录本身或散文件，跳过
                name = name.substring(slash + 1);
                if (name.isEmpty()) continue;
                File out = new File(dir, name);
                String canonical = out.getCanonicalPath();
                if (!canonical.equals(root) && !canonical.startsWith(root + File.separator)) {
                    throw new IOException("压缩包路径穿越：" + e.getName());
                }
                if (e.isDirectory()) {
                    out.mkdirs();
                    continue;
                }
                File parent = out.getParentFile();
                if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
                    throw new IOException("无法创建目录：" + parent);
                }
                OutputStream os = new FileOutputStream(out);
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = tin.read(buf)) > 0) os.write(buf, 0, n);
                os.close();
                if (name.startsWith("bin/") || name.endsWith(".so")) out.setExecutable(true, false);
            }
        } finally {
            tin.close();
        }
    }

    /** 给界面显示的一行状态。 */
    public static String status(File gameDir) {
        File java = javaExecutable(gameDir);
        if (java == null) return "未安装（点按钮自动下载 " + abi() + " 版 Java " + VERSION + "）";
        return String.format(Locale.ROOT, "已就绪：%s", java.getAbsolutePath());
    }
}
