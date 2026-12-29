package com.cubelauncher.core;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * WE Loader（CrispyTank/we_loader）集成。
 *
 * <p>WE Loader 官方发布的是「启动器分发包」：{@code versions/WE-Loader-2.5.0/} 里的版本清单
 * （{@code inheritsFrom=1.20.1}、{@code mainClass=net.minecraft.client.main.Main}、
 * {@code -javaagent:${libraries_directory}/...=.../mods}）加 {@code libraries/io/weloader/...} 里的加载器 jar，
 * 本身就是给 HMCL 类启动器一键安装用的结构。这里做三件事：下载分发包、只解压 versions/ 与 libraries/、
 * 按版本清单里的 SHA-1 复核加载器 jar。</p>
 *
 * <p>加载器本身不分发进本启动器：所有文件在用户机器上从 GitHub Releases 下载，许可与归属见发布包内的
 * LICENSE / LICENSES / THIRD_PARTY_NOTICES。</p>
 */
public final class WeLoader {

    /** 当前集成的 WE Loader 版本。 */
    public static final String VERSION = "2.5.0";
    public static final String VERSION_ID = "WE-Loader-" + VERSION;
    public static final String ZIP_FILE = VERSION_ID + "-dist.zip";
    public static final String REPO = "CrispyTank/we_loader";
    public static final String DEFAULT_URL =
            "https://github.com/" + REPO + "/releases/download/v" + VERSION + "/" + ZIP_FILE;

    private WeLoader() {
    }

    /** 允许用 -Dcubelauncher.we.url=... 指向镜像或本地 HTTP 服务（自测/内网用）。 */
    public static String zipUrl() {
        String s = System.getProperty("cubelauncher.we.url");
        return s == null || s.trim().isEmpty() ? DEFAULT_URL : s.trim();
    }

    /** 已安装的 WE Loader 版本 id（取 versions 下最新的 WE-Loader-*），没有则返回 null。 */
    public static String installedId(GamePaths paths) {
        File dir = paths.versionsDir();
        File[] subs = dir.listFiles();
        String best = null;
        if (subs != null) {
            for (File d : subs) {
                String name = d.getName();
                if (!d.isDirectory() || !name.startsWith("WE-Loader-")) continue;
                if (!new File(d, name + ".json").isFile()) continue;
                if (best == null || compare(name, best) > 0) best = name;
            }
        }
        return best;
    }

    /** 版本号按点分段比较，2.10.0 > 2.9.0。 */
    private static int compare(String a, String b) {
        String[] x = a.replace("WE-Loader-", "").split("[.-]");
        String[] y = b.replace("WE-Loader-", "").split("[.-]");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int xi = i < x.length ? num(x[i]) : 0;
            int yi = i < y.length ? num(y[i]) : 0;
            if (xi != yi) return xi - yi;
        }
        return 0;
    }

    private static int num(String s) {
        try {
            return Integer.parseInt(s);
        } catch (Exception e) {
            return 0;
        }
    }

    /** 分发包缓存位置：&lt;gameDir&gt;/.cubelauncher/cache/we/。 */
    public static File cacheFile(GamePaths paths) {
        return new File(new File(paths.metaCacheDir(), "cache/we"), ZIP_FILE);
    }

    /** 下载分发包（已存在且 &gt;1MB 视为可复用），返回本地文件。 */
    public static File download(GamePaths paths, ProgressListener listener) throws IOException {
        File zip = cacheFile(paths);
        if (zip.isFile() && zip.length() > 1024 * 1024) {
            if (listener != null) listener.onLog("复用已下载的 WE Loader 分发包：" + zip);
            return zip;
        }
        if (listener != null) listener.onLog("下载 WE Loader " + VERSION + "：" + zipUrl());
        Http.Result r = Http.download(zipUrl(), zip, null, -1, listener, "WE Loader " + VERSION);
        if (listener != null) listener.onLog("WE Loader 分发包：" + r + "（" + zip.length() + " 字节）");
        return zip;
    }

    /**
     * 解压分发包到游戏目录。只接受 versions/ 与 libraries/ 两个顶层目录，其余（LICENSE、wiki、示例源码等）
     * 忽略；每条路径都做规范路径校验，防止 zip 路径穿越。
     */
    public static String install(File zip, GamePaths paths, ProgressListener listener) throws IOException {
        if (zip == null || !zip.isFile()) throw new IOException("WE Loader 分发包不存在：" + zip);
        String root = paths.root.getCanonicalPath();
        int files = 0;
        ZipFile zf = new ZipFile(zip);
        try {
            Enumeration<? extends ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                String name = e.getName().replace('\\', '/');
                if (!(name.startsWith("versions/") || name.startsWith("libraries/"))) continue;
                File out = new File(paths.root, name);
                String canonical = out.getCanonicalPath();
                if (!canonical.equals(root) && !canonical.startsWith(root + File.separator)) {
                    throw new IOException("分发包路径穿越：" + name);
                }
                if (e.isDirectory()) {
                    out.mkdirs();
                    continue;
                }
                File parent = out.getParentFile();
                if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
                    throw new IOException("无法创建目录：" + parent);
                }
                InputStream in = zf.getInputStream(e);
                OutputStream os = new FileOutputStream(out);
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                in.close();
                os.close();
                files++;
            }
        } finally {
            zf.close();
        }
        String id = installedId(paths);
        if (id == null) throw new IOException("分发包中没有 versions/WE-Loader-*/ 目录");
        if (listener != null) listener.onLog("已解压 WE Loader " + id + "：" + files + " 个文件 → " + paths.root);
        verify(paths, id, listener);
        return id;
    }

    /** 用版本清单里声明的 SHA-1 复核加载器 jar；不一致直接报错，避免带病启动。 */
    public static void verify(GamePaths paths, String id, ProgressListener listener) throws IOException {
        File json = paths.versionJson(id);
        if (!json.isFile()) throw new IOException("缺少版本清单：" + json);
        Map<String, Object> root = Json.parseObject(VersionMeta.readText(json));
        for (Object o : Json.arr(root.get("libraries"))) {
            Map<String, Object> lib = Json.obj(o);
            Map<String, Object> art = Json.obj(Json.obj(lib.get("downloads")).get("artifact"));
            String path = Json.str(art, "path");
            String sha1 = Json.str(art, "sha1");
            if (path == null || path.isEmpty()) continue;
            File jar = new File(paths.librariesDir(), path);
            if (!jar.isFile()) throw new IOException("加载器 jar 缺失：" + jar);
            if (sha1 == null || sha1.isEmpty()) continue;
            String actual = Http.sha1Of(jar);
            if (!sha1.equalsIgnoreCase(actual)) {
                throw new IOException("加载器 jar 校验失败：" + jar.getName()
                        + "（期望 " + sha1 + "，实际 " + actual + "），请重新下载分发包");
            }
            if (listener != null) listener.onLog("加载器校验通过：" + path + "（" + jar.length() + " 字节）");
        }
    }

    /** 分发包里附带的示例模组（相对 versions/&lt;id&gt;/mods/ 的文件名）。 */
    public static List<String> exampleMods(GamePaths paths, String id) {
        List<String> out = new ArrayList<String>();
        File dir = new File(paths.versionDir(id), "mods");
        File[] files = dir.listFiles();
        if (files == null) return out;
        for (File f : files) {
            if (f.isFile() && f.getName().endsWith(".jar")) out.add(f.getName());
        }
        java.util.Collections.sort(out);
        return out;
    }
}
