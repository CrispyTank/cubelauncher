package com.cubelauncher.core;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Java 运行时探测、版本识别，以及在缺 Java 时从 Adoptium（Temurin）拉取 JRE。 */
public final class JavaRuntime {

    public static final class Jvm {
        public final File javaExecutable;
        public final int major;
        public final String versionLine;

        public Jvm(File javaExecutable, int major, String versionLine) {
            this.javaExecutable = javaExecutable;
            this.major = major;
            this.versionLine = versionLine;
        }

        public String label() {
            return "Java " + major + "  ·  " + javaExecutable.getParentFile();
        }

        @Override
        public String toString() {
            return label();
        }
    }

    private JavaRuntime() {
    }

    private static final Pattern VERSION_PATTERN = Pattern.compile("\"([^\"]+)\"");

    /** 桌面端扫描所有常见安装位置；Android 返回空列表（手机版走外部运行环境）。 */
    public static List<Jvm> detect(GamePaths paths, String configuredPath) {
        List<File> candidates = new ArrayList<File>();
        if (configuredPath != null && !configuredPath.trim().isEmpty()) {
            candidates.add(resolveExecutable(new File(configuredPath.trim())));
        }
        String os = Rules.detectOsName();
        String exe = "windows".equals(os) ? "java.exe" : "java";

        String javaHome = System.getenv("JAVA_HOME");
        if (javaHome != null && !javaHome.isEmpty()) {
            candidates.add(new File(new File(javaHome, "bin"), exe));
        }
        if (paths != null) {
            File runtime = paths.runtimeDir();
            File[] kids = runtime.listFiles();
            if (kids != null) {
                for (File k : kids) candidates.add(new File(new File(k, "bin"), exe));
            }
        }
        candidates.add(new File(new File(System.getProperty("java.home", ""), "bin"), exe));

        if ("windows".equals(os)) {
            addGlob(candidates, "C:\\Program Files\\Java", exe);
            addGlob(candidates, "C:\\Program Files (x86)\\Java", exe);
            addGlob(candidates, "C:\\Program Files\\Eclipse Adoptium", exe);
            addGlob(candidates, "C:\\Program Files\\Microsoft", exe);
            String local = System.getenv("LOCALAPPDATA");
            if (local != null) {
                addGlob(candidates, local + "\\Programs\\Eclipse Adoptium", exe);
                addGlob(candidates, local + "\\Programs\\Java", exe);
                addGlob(candidates, local + "\\Programs\\Microsoft", exe);
            }
        } else if ("osx".equals(os)) {
            addGlob(candidates, "/Library/Java/JavaVirtualMachines", "Contents/Home/bin/" + exe);
            addGlob(candidates, System.getProperty("user.home", "") + "/Library/Java/JavaVirtualMachines",
                    "Contents/Home/bin/" + exe);
        } else {
            addGlob(candidates, "/usr/lib/jvm", "bin/" + exe);
            addGlob(candidates, "/usr/java", "bin/" + exe);
            addGlob(candidates, "/opt/java", "bin/" + exe);
        }

        List<Jvm> found = new ArrayList<Jvm>();
        Set<String> seen = new HashSet<String>();
        for (File f : candidates) {
            if (f == null || !f.isFile()) continue;
            String key;
            try {
                key = f.getCanonicalPath();
            } catch (IOException e) {
                key = f.getAbsolutePath();
            }
            if (!seen.add(key)) continue;
            int major = majorOf(f);
            if (major > 0) found.add(new Jvm(f, major, ""));
        }
        Collections.sort(found, new Comparator<Jvm>() {
            public int compare(Jvm a, Jvm b) {
                if (a.major != b.major) return b.major - a.major;
                return a.javaExecutable.getAbsolutePath().compareTo(b.javaExecutable.getAbsolutePath());
            }
        });
        return found;
    }

    /**
     * 挑选运行时：优先与需求完全一致的版本（老版本对 Java 8 敏感），
     * 否则选满足要求的最小版本；都没有返回 null。
     */
    public static Jvm pick(List<Jvm> list, int requiredMajor) {
        Jvm exact = null;
        Jvm smallest = null;
        for (Jvm j : list) {
            if (j.major == requiredMajor) exact = j;
            if (j.major >= requiredMajor) {
                if (smallest == null || j.major < smallest.major) smallest = j;
            }
        }
        return exact != null ? exact : smallest;
    }

    public static int majorOf(File javaExe) {
        try {
            ProcessBuilder pb = new ProcessBuilder(javaExe.getAbsolutePath(), "-version");
            pb.redirectErrorStream(true);
            Process p = pb.start();
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            int lines = 0;
            while ((line = r.readLine()) != null && lines < 5) {
                sb.append(line).append('\n');
                lines++;
            }
            r.close();
            p.waitFor();
            return parseMajor(sb.toString());
        } catch (Exception e) {
            return -1;
        }
    }

    public static int parseMajor(String versionOutput) {
        if (versionOutput == null) return -1;
        Matcher m = VERSION_PATTERN.matcher(versionOutput);
        if (!m.find()) return -1;
        String ver = m.group(1);
        if (ver.startsWith("1.")) {
            String[] parts = ver.split("\\.");
            if (parts.length > 1) {
                try {
                    return Integer.parseInt(parts[1]);
                } catch (NumberFormatException e) {
                    return -1;
                }
            }
        }
        int dot = ver.indexOf('.');
        String major = dot > 0 ? ver.substring(0, dot) : ver;
        try {
            return Integer.parseInt(major);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static File resolveExecutable(File path) {
        if (path.isDirectory()) {
            String exe = "windows".equals(Rules.detectOsName()) ? "java.exe" : "java";
            return new File(new File(path, "bin"), exe);
        }
        return path;
    }

    private static void addGlob(List<File> out, String dir, String suffix) {
        File d = new File(dir);
        File[] kids = d.listFiles();
        if (kids == null) return;
        for (File k : kids) {
            out.add(new File(k, suffix));
        }
    }

    // ------------------------------------------------------------------
    // Adoptium JRE 自动安装
    // ------------------------------------------------------------------

    /**
     * 从 Adoptium 下载并安装 JRE 到 runtime/ 目录，返回 java 可执行文件。
     * 仅在桌面端使用；Android 不支持（需要外部运行环境）。
     */
    public static Jvm installJre(GamePaths paths, int major, ProgressListener listener) throws IOException {
        String os = Rules.detectOsName();
        String osParam = "windows".equals(os) ? "windows" : ("osx".equals(os) ? "mac" : "linux");
        String arch = "x86_64".equals(Rules.detectOsArch()) ? "x64" : ("aarch64".equals(Rules.detectOsArch()) ? "aarch64" : "x86");
        String api = "https://api.adoptium.net/v3/assets/latest/" + major
                + "/hotspot?os=" + osParam + "&architecture=" + arch + "&image_type=jre";
        listener.onLog("查询 Adoptium JRE：" + api);
        String text = Http.getText(api);
        List<Object> arr = Json.arr(Json.parse(text));
        if (arr.isEmpty()) throw new IOException("Adoptium 没有返回可用的 JRE（Java " + major + " / " + osParam + "-" + arch + "）");
        MapFirst first = new MapFirst(arr.get(0));
        String link = first.str("binary", "package", "link");
        String name = first.str("binary", "package", "name");
        String sha256 = first.str("binary", "package", "checksum");
        if (link == null) throw new IOException("Adoptium 返回缺少下载链接");
        File dir = new File(paths.runtimeDir(), "jre-" + major + "-" + arch);
        dir.mkdirs();
        File archive = new File(dir, name != null ? name : "jre.zip");
        listener.onLog("下载 JRE：" + link);
        Http.download(link, archive, null, -1, listener, "JRE " + major);
        if (sha256 != null && !sha256.isEmpty()) {
            // Adoptium 给的是 SHA-256，这里做一次校验
            String actual = sha256Of(archive);
            if (!sha256.equalsIgnoreCase(actual)) {
                archive.delete();
                throw new IOException("JRE 校验失败（SHA-256 不匹配）");
            }
        }
        listener.onLog("解压 JRE → " + dir);
        if (archive.getName().endsWith(".zip")) {
            unzip(archive, dir);
        } else {
            untargz(archive, dir);
        }
        archive.delete();
        File javaExe = findJavaExecutable(dir);
        if (javaExe == null) throw new IOException("解压后未找到 java 可执行文件");
        int detected = majorOf(javaExe);
        return new Jvm(javaExe, detected > 0 ? detected : major, "");
    }

    private static String sha256Of(File f) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            InputStream in = new java.io.FileInputStream(f);
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            in.close();
            return Http.toHex(md.digest());
        } catch (Exception e) {
            return "";
        }
    }

    private static File findJavaExecutable(File root) {
        String exe = "windows".equals(Rules.detectOsName()) ? "java.exe" : "java";
        File direct = new File(new File(root, "bin"), exe);
        if (direct.isFile()) return direct;
        File[] kids = root.listFiles();
        if (kids != null) {
            for (File k : kids) {
                File f = findJavaExecutable(k);
                if (f != null) return f;
            }
        }
        return null;
    }

    public static void unzip(File zip, File target) throws IOException {
        ZipFile zf = new ZipFile(zip);
        java.util.Enumeration<? extends ZipEntry> en = zf.entries();
        while (en.hasMoreElements()) {
            ZipEntry e = en.nextElement();
            File out = new File(target, e.getName());
            if (!out.getCanonicalPath().startsWith(target.getCanonicalPath())) {
                throw new IOException("压缩包路径穿越：" + e.getName());
            }
            if (e.isDirectory()) {
                out.mkdirs();
                continue;
            }
            File parent = out.getParentFile();
            if (parent != null) parent.mkdirs();
            InputStream in = zf.getInputStream(e);
            OutputStream os = new FileOutputStream(out);
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            in.close();
            os.close();
        }
        zf.close();
    }

    public static void untargz(File tgz, File target) throws IOException {
        InputStream in = new GZIPInputStream(new java.io.FileInputStream(tgz));
        java.io.BufferedInputStream bin = new java.io.BufferedInputStream(in, 64 * 1024);
        byte[] header = new byte[512];
        while (true) {
            int read = readFully(bin, header, 512);
            if (read < 512) break;
            String name = tarString(header, 0, 100);
            if (name.isEmpty()) break;
            long size = tarOctal(header, 124, 12);
            char type = (char) header[156];
            String prefix = tarString(header, 345, 155);
            String full = prefix.isEmpty() ? name : prefix + "/" + name;
            if (full.startsWith("./")) full = full.substring(2);
            if (type == '0' || type == '\0') {
                File out = new File(target, full);
                if (!out.getCanonicalPath().startsWith(target.getCanonicalPath())) {
                    throw new IOException("压缩包路径穿越：" + full);
                }
                File parent = out.getParentFile();
                if (parent != null) parent.mkdirs();
                OutputStream os = new FileOutputStream(out);
                copyBytes(bin, os, size);
                os.close();
                skipPadding(bin, size);
            } else if (type == '5') {
                new File(target, full).mkdirs();
            } else {
                skipBytes(bin, size);
                skipPadding(bin, size);
            }
        }
        bin.close();
    }

    private static void copyBytes(InputStream in, OutputStream out, long count) throws IOException {
        byte[] buf = new byte[64 * 1024];
        long left = count;
        while (left > 0) {
            int want = (int) Math.min(buf.length, left);
            int n = in.read(buf, 0, want);
            if (n < 0) break;
            out.write(buf, 0, n);
            left -= n;
        }
    }

    private static void skipBytes(InputStream in, long count) throws IOException {
        long left = count;
        byte[] buf = new byte[8192];
        while (left > 0) {
            int n = in.read(buf, 0, (int) Math.min(buf.length, left));
            if (n < 0) break;
            left -= n;
        }
    }

    private static void skipPadding(InputStream in, long size) throws IOException {
        long pad = (512 - (size % 512)) % 512;
        skipBytes(in, pad);
    }

    private static int readFully(InputStream in, byte[] buf, int len) throws IOException {
        int off = 0;
        while (off < len) {
            int n = in.read(buf, off, len - off);
            if (n < 0) break;
            off += n;
        }
        return off;
    }

    private static String tarString(byte[] b, int off, int len) {
        int end = off;
        while (end < off + len && b[end] != 0) end++;
        return new String(b, off, end - off).trim();
    }

    private static long tarOctal(byte[] b, int off, int len) {
        String s = tarString(b, off, len);
        if (s.isEmpty()) return 0;
        try {
            return Long.parseLong(s, 8);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** 小工具：按路径读嵌套 JSON 字符串。 */
    static final class MapFirst {
        private final Object root;

        MapFirst(Object root) {
            this.root = root;
        }

        Map<String, Object> map() {
            return Json.obj(root);
        }

        String str(String... path) {
            Object cur = root;
            for (String p : path) {
                if (!(cur instanceof java.util.Map)) return null;
                cur = ((java.util.Map<?, ?>) cur).get(p);
            }
            return cur == null ? null : String.valueOf(cur);
        }
    }
}
