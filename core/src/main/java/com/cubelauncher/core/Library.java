package com.cubelauncher.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** version JSON 的一条 library（含 Maven 坐标、下载地址、原生库分类器与规则）。 */
public final class Library {

    public final String name;
    public final String path;
    public final String url;
    /** 版本清单没给下载地址：只认本地已存在的文件（WE Loader 这类「启动器分发包」就是这样）。 */
    public final boolean localOnly;
    public final String sha1;
    public final long size;
    public final List<Object> rules;
    public final Map<String, Object> natives;
    public final List<String> extractExclude;
    public final Map<String, Object> classifiers;

    private Library(String name, String path, String url, boolean localOnly, String sha1, long size, List<Object> rules,
                    Map<String, Object> natives, List<String> extractExclude, Map<String, Object> classifiers) {
        this.name = name;
        this.path = path;
        this.url = url;
        this.localOnly = localOnly;
        this.sha1 = sha1;
        this.size = size;
        this.rules = rules;
        this.natives = natives;
        this.extractExclude = extractExclude;
        this.classifiers = classifiers;
    }

    public static Library parse(Object o) {
        Map<String, Object> m = Json.obj(o);
        String name = Json.str(m, "name", "");
        Map<String, Object> downloads = Json.obj(m.get("downloads"));
        Map<String, Object> artifact = Json.obj(downloads.get("artifact"));
        Map<String, Object> classifiers = Json.obj(downloads.get("classifiers"));

        String path = Json.str(artifact, "path");
        if (path == null || path.isEmpty()) path = mavenPath(name);
        String url = Json.str(artifact, "url");
        boolean localOnly = url == null || url.isEmpty();
        if (localOnly) url = "";   // 不编造下载地址，免得去 libraries.minecraft.net 撞 404

        List<String> excludes = new ArrayList<String>();
        Map<String, Object> extract = Json.obj(m.get("extract"));
        for (Object e : Json.arr(extract.get("exclude"))) excludes.add(String.valueOf(e));

        return new Library(name, path, url, localOnly, Json.str(artifact, "sha1"), Json.num(artifact, "size", -1),
                Json.arr(m.get("rules")), Json.obj(m.get("natives")), excludes, classifiers);
    }

    /** com.mojang:authlib:3.11.49 -> com/mojang/authlib/3.11.49/authlib-3.11.49.jar */
    public static String mavenPath(String name) {
        if (name == null || name.isEmpty()) return "unknown.jar";
        String n = name;
        int at = n.indexOf('@');
        String ext = "jar";
        if (at > 0) {
            ext = n.substring(at + 1);
            n = n.substring(0, at);
        }
        String[] parts = n.split(":");
        String group = parts.length > 0 ? parts[0] : "unknown";
        String artifact = parts.length > 1 ? parts[1] : "unknown";
        String version = parts.length > 2 ? parts[2] : "0";
        String classifier = parts.length > 3 ? parts[3] : null;
        StringBuilder sb = new StringBuilder();
        sb.append(group.replace('.', '/')).append('/')
                .append(artifact).append('/')
                .append(version).append('/')
                .append(artifact).append('-').append(version);
        if (classifier != null && !classifier.isEmpty()) sb.append('-').append(classifier);
        sb.append('.').append(ext);
        return sb.toString();
    }

    public boolean allowed(Rules r) {
        return r.allows(rules);
    }

    /** 当前平台对应的原生库分类器（可能为 null，表示该库没有原生包）。 */
    public String nativesClassifier(String osName, String osArch) {
        if (natives == null || natives.isEmpty()) return null;
        String c = null;
        Object v = natives.get(osName);
        if (v == null && "android".equals(osName)) v = natives.get("linux");
        if (v != null) c = String.valueOf(v);
        if (c == null) return null;
        String archBits = "x86_64".equals(osArch) || "aarch64".equals(osArch) || "arm64".equals(osArch) ? "64" : "32";
        return c.replace("${arch}", archBits);
    }

    /** 原生库的下载信息：优先 classifiers，缺失时按 Maven 规则拼地址。 */
    public Artifact nativeArtifact(String osName, String osArch) {
        String classifier = nativesClassifier(osName, osArch);
        if (classifier == null) return null;
        Map<String, Object> c = Json.obj(classifiers.get(classifier));
        String p = Json.str(c, "path");
        if (p == null || p.isEmpty()) {
            String base = name;
            if (base.indexOf(':') >= 0 && base.split(":").length == 3) base = base + ":" + classifier;
            p = mavenPath(base);
        }
        String u = Json.str(c, "url");
        if (u == null || u.isEmpty()) u = "https://libraries.minecraft.net/" + p;
        return new Artifact(p, u, Json.str(c, "sha1"), Json.num(c, "size", -1), classifier);
    }

    public Artifact artifact() {
        return new Artifact(path, url, sha1, size, null);
    }

    public static final class Artifact {
        public final String path;
        public final String url;
        public final String sha1;
        public final long size;
        public final String classifier;

        public Artifact(String path, String url, String sha1, long size, String classifier) {
            this.path = path;
            this.url = url;
            this.sha1 = sha1;
            this.size = size;
            this.classifier = classifier;
        }
    }

    @Override
    public String toString() {
        return name;
    }
}
