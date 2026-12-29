package com.cubelauncher.core;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 全量版本清单（version_manifest_v2.json / version_manifest.json）。
 * 包含每一个版本的名称、类型、发布时间、详情链接与 SHA-1，可导出 CSV。
 */
public final class Manifest {

    public final String latestRelease;
    public final String latestSnapshot;
    public final List<Entry> versions;
    public final String sourceUrl;
    public final boolean fromCache;

    private Manifest(String latestRelease, String latestSnapshot, List<Entry> versions,
                     String sourceUrl, boolean fromCache) {
        this.latestRelease = latestRelease;
        this.latestSnapshot = latestSnapshot;
        this.versions = versions;
        this.sourceUrl = sourceUrl;
        this.fromCache = fromCache;
    }

    public Entry find(String id) {
        for (Entry e : versions) {
            if (e.id.equals(id)) return e;
        }
        return null;
    }

    public List<Entry> filter(String keyword, String type) {
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        List<Entry> out = new ArrayList<Entry>();
        for (Entry e : versions) {
            if (type != null && !type.isEmpty() && !"all".equals(type) && !type.equals(e.type)) continue;
            if (!kw.isEmpty() && !e.id.toLowerCase().contains(kw)) continue;
            out.add(e);
        }
        return out;
    }

    /** 导出全量清单为 CSV（Excel 可直接打开）。 */
    public String toCsv() {
        StringBuilder sb = new StringBuilder("版本名称,类型,发布时间,详情链接,SHA-1,合规等级\n");
        for (Entry e : versions) {
            sb.append(csv(e.id)).append(',')
                    .append(csv(e.type)).append(',')
                    .append(csv(e.releaseTime)).append(',')
                    .append(csv(e.url)).append(',')
                    .append(csv(e.sha1)).append(',')
                    .append(e.complianceLevel).append('\n');
        }
        return sb.toString();
    }

    private static String csv(String s) {
        if (s == null) return "";
        if (s.indexOf(',') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0) {
            return '"' + s.replace("\"", "\"\"") + '"';
        }
        return s;
    }

    /**
     * 抓取清单：先镜像、后官方；全部失败时读本地缓存，保证离线也能看到上次的版本列表。
     */
    public static Manifest fetch(Mirror mirror, File cacheDir, ProgressListener listener) throws IOException {
        IOException last = null;
        File cache = new File(cacheDir, "version_manifest_v2.json");
        List<String> urls = mirror.candidates(Mirror.OFFICIAL_MANIFEST, true);
        for (String url : urls) {
            try {
                if (listener != null) listener.onLog("拉取版本清单：" + url);
                byte[] bytes = Http.getBytes(url, 32 << 20);
                String text = new String(bytes, "UTF-8");
                Manifest m = parse(text, url, false);
                writeCache(cache, bytes);
                return m;
            } catch (Exception e) {
                last = e instanceof IOException ? (IOException) e : new IOException(e.toString());
                if (listener != null) listener.onLog("清单拉取失败（" + url + "）：" + e.getMessage());
            }
        }
        if (cache.isFile()) {
            if (listener != null) listener.onLog("网络不可用，改用本地缓存的版本清单：" + cache);
            return parse(readText(cache), cache.getPath(), true);
        }
        throw last != null ? last : new IOException("无法获取版本清单");
    }

    public static Manifest parse(String text, String sourceUrl, boolean fromCache) {
        Map<String, Object> root = Json.parseObject(text);
        Map<String, Object> latest = Json.obj(root.get("latest"));
        List<Entry> list = new ArrayList<Entry>();
        for (Object o : Json.arr(root.get("versions"))) {
            Map<String, Object> v = Json.obj(o);
            String id = Json.str(v, "id");
            if (id == null) continue;
            list.add(new Entry(
                    id,
                    Json.str(v, "type", "release"),
                    Json.str(v, "url"),
                    Json.str(v, "time"),
                    Json.str(v, "releaseTime"),
                    Json.str(v, "sha1"),
                    Json.num(v, "complianceLevel", 0)
            ));
        }
        return new Manifest(Json.str(latest, "release"), Json.str(latest, "snapshot"),
                list, sourceUrl, fromCache);
    }

    private static void writeCache(File f, byte[] bytes) {
        try {
            File parent = f.getParentFile();
            if (parent != null) parent.mkdirs();
            FileOutputStream out = new FileOutputStream(f);
            out.write(bytes);
            out.close();
        } catch (IOException ignored) {
        }
    }

    /** 本地派生版本（WE-Loader-* / fabric-loader-* / 其他手动放置）的清单条目。 */
    public static Entry localEntry(String id) {
        String type = "local";
        if (id != null && id.startsWith("WE-Loader-")) type = "we";
        else if (id != null && id.startsWith("fabric-loader-")) type = "fabric";
        return new Entry(id, type, "", "", "", "", 0);
    }

    /** 把本地版本放到列表最前面，方便直接选中启动；远端清单里已有的同 id 以远端为准。 */
    public static Manifest mergeLocal(Manifest base, java.util.List<Entry> locals) {
        if (base == null) return null;
        if (locals == null || locals.isEmpty()) return base;
        List<Entry> all = new ArrayList<Entry>();
        for (Entry e : locals) {
            if (base.find(e.id) == null) all.add(e);
        }
        all.addAll(base.versions);
        return new Manifest(base.latestRelease, base.latestSnapshot, all, base.sourceUrl, base.fromCache);
    }

    private static String readText(File f) throws IOException {
        FileInputStream in = new FileInputStream(f);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[64 * 1024];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return new String(out.toByteArray(), "UTF-8");
    }

    public static final class Entry {
        public final String id;
        public final String type;
        public final String url;
        public final String time;
        public final String releaseTime;
        public final String sha1;
        public final long complianceLevel;

        public Entry(String id, String type, String url, String time, String releaseTime,
                     String sha1, long complianceLevel) {
            this.id = id;
            this.type = type;
            this.url = url;
            this.time = time;
            this.releaseTime = releaseTime;
            this.sha1 = sha1;
            this.complianceLevel = complianceLevel;
        }

        public String typeLabel() {
            if ("release".equals(type)) return "正式版";
            if ("snapshot".equals(type)) return "快照";
            if ("old_beta".equals(type)) return "远古 Beta";
            if ("old_alpha".equals(type)) return "远古 Alpha";
            if ("we".equals(type)) return "WE 加载器";
            if ("fabric".equals(type)) return "Fabric 加载器";
            if ("local".equals(type)) return "本地版本";
            return type;
        }

        /** 是否为仅存在于本地 versions/ 的派生版本（WE / Fabric / 其他）。 */
        public boolean isLocal() {
            return "we".equals(type) || "fabric".equals(type) || "local".equals(type);
        }

        @Override
        public String toString() {
            return id + " [" + typeLabel() + "] " + (releaseTime == null ? "" : releaseTime);
        }
    }
}
