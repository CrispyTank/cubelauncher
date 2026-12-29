package com.cubelauncher.core;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * 版本元数据（versions/&lt;id&gt;/&lt;id&gt;.json）的解析与父子合并。
 * 支持 1.13+ 的 arguments 结构、旧版 minecraftArguments、inheritsFrom（Fabric 等派生版本）。
 */
public final class VersionMeta {

    public String id = "";
    public String type = "release";
    public String mainClass = "";
    public String assetsId = "";
    public String inheritsFrom;
    public String jar;
    public String releaseTime;

    public String clientUrl;
    public String clientSha1;
    public long clientSize = -1;

    public String assetIndexId;
    public String assetIndexUrl;
    public String assetIndexSha1;
    public long assetIndexSize = -1;
    public long assetTotalSize;
    public boolean assetMapToResources;
    public boolean assetVirtual;

    public long javaMajor;
    public String javaComponent;

    public List<Library> libraries = new ArrayList<Library>();
    public List<Object> gameArgs = new ArrayList<Object>();
    public List<Object> jvmArgs = new ArrayList<Object>();
    public String minecraftArguments;

    public String logArgument;
    public String logFileId;
    public String logFileUrl;
    public String logFileSha1;
    public long logFileSize = -1;

    public String rawJson;
    public File jsonFile;

    public static VersionMeta parse(String text, File file) {
        Map<String, Object> m = Json.parseObject(text);
        VersionMeta v = new VersionMeta();
        v.rawJson = text;
        v.jsonFile = file;
        v.id = Json.str(m, "id", "");
        v.type = Json.str(m, "type", "release");
        v.mainClass = Json.str(m, "mainClass", "");
        v.assetsId = Json.str(m, "assets", "");
        v.inheritsFrom = Json.str(m, "inheritsFrom");
        v.jar = Json.str(m, "jar");
        v.releaseTime = Json.str(m, "releaseTime");

        Map<String, Object> downloads = Json.obj(m.get("downloads"));
        Map<String, Object> client = Json.obj(downloads.get("client"));
        v.clientUrl = Json.str(client, "url");
        v.clientSha1 = Json.str(client, "sha1");
        v.clientSize = Json.num(client, "size", -1);

        Map<String, Object> ai = Json.obj(m.get("assetIndex"));
        v.assetIndexId = Json.str(ai, "id", v.assetsId);
        v.assetIndexUrl = Json.str(ai, "url");
        v.assetIndexSha1 = Json.str(ai, "sha1");
        v.assetIndexSize = Json.num(ai, "size", -1);
        v.assetTotalSize = Json.num(ai, "totalSize", 0);
        v.assetMapToResources = Json.bool(ai, "map_to_resources", false) || Json.bool(m, "map_to_resources", false);
        v.assetVirtual = Json.bool(ai, "virtual", false);

        Map<String, Object> jv = Json.obj(m.get("javaVersion"));
        v.javaMajor = Json.num(jv, "majorVersion", 0);
        v.javaComponent = Json.str(jv, "component");

        for (Object o : Json.arr(m.get("libraries"))) {
            v.libraries.add(Library.parse(o));
        }

        Map<String, Object> args = Json.obj(m.get("arguments"));
        v.gameArgs = Json.arr(args.get("game"));
        v.jvmArgs = Json.arr(args.get("jvm"));
        v.minecraftArguments = Json.str(m, "minecraftArguments");

        Map<String, Object> logging = Json.obj(m.get("logging"));
        Map<String, Object> lc = Json.obj(logging.get("client"));
        v.logArgument = Json.str(lc, "argument");
        Map<String, Object> lf = Json.obj(lc.get("file"));
        v.logFileId = Json.str(lf, "id");
        v.logFileUrl = Json.str(lf, "url");
        v.logFileSha1 = Json.str(lf, "sha1");
        v.logFileSize = Json.num(lf, "size", -1);
        return v;
    }

    public static VersionMeta load(File json) throws IOException {
        return parse(readText(json), json);
    }

    /**
     * 合并父版本：子版本优先的字段保留，库与参数按「父在前、子在后」拼接（同名库以子为准）。
     */
    public VersionMeta merge(VersionMeta parent) {
        if (parent == null) return this;
        VersionMeta r = new VersionMeta();
        r.rawJson = rawJson;
        r.jsonFile = jsonFile;
        r.id = id.isEmpty() ? parent.id : id;
        r.type = type == null || type.isEmpty() ? parent.type : type;
        r.mainClass = mainClass == null || mainClass.isEmpty() ? parent.mainClass : mainClass;
        r.assetsId = assetsId == null || assetsId.isEmpty() ? parent.assetsId : assetsId;
        r.inheritsFrom = inheritsFrom;
        r.jar = jar;
        r.releaseTime = releaseTime != null ? releaseTime : parent.releaseTime;

        r.clientUrl = clientUrl != null ? clientUrl : parent.clientUrl;
        r.clientSha1 = clientSha1 != null ? clientSha1 : parent.clientSha1;
        r.clientSize = clientSize > 0 ? clientSize : parent.clientSize;

        r.assetIndexId = assetIndexId != null && !assetIndexId.isEmpty() ? assetIndexId : parent.assetIndexId;
        r.assetIndexUrl = assetIndexUrl != null ? assetIndexUrl : parent.assetIndexUrl;
        r.assetIndexSha1 = assetIndexSha1 != null ? assetIndexSha1 : parent.assetIndexSha1;
        r.assetIndexSize = assetIndexSize > 0 ? assetIndexSize : parent.assetIndexSize;
        r.assetTotalSize = assetTotalSize > 0 ? assetTotalSize : parent.assetTotalSize;
        r.assetMapToResources = assetMapToResources || parent.assetMapToResources;
        r.assetVirtual = assetVirtual || parent.assetVirtual;

        r.javaMajor = javaMajor > 0 ? javaMajor : parent.javaMajor;
        r.javaComponent = javaComponent != null ? javaComponent : parent.javaComponent;

        Map<String, Library> byName = new LinkedHashMap<String, Library>();
        for (Library l : parent.libraries) byName.put(l.name, l);
        for (Library l : libraries) byName.put(l.name, l);
        r.libraries = new ArrayList<Library>(byName.values());

        r.gameArgs = new ArrayList<Object>(parent.gameArgs);
        r.gameArgs.addAll(gameArgs);
        r.jvmArgs = new ArrayList<Object>(parent.jvmArgs);
        r.jvmArgs.addAll(jvmArgs);
        r.minecraftArguments = minecraftArguments != null && !minecraftArguments.isEmpty()
                ? minecraftArguments : parent.minecraftArguments;

        r.logArgument = logArgument != null ? logArgument : parent.logArgument;
        r.logFileId = logFileId != null ? logFileId : parent.logFileId;
        r.logFileUrl = logFileUrl != null ? logFileUrl : parent.logFileUrl;
        r.logFileSha1 = logFileSha1 != null ? logFileSha1 : parent.logFileSha1;
        r.logFileSize = logFileSize > 0 ? logFileSize : parent.logFileSize;
        return r;
    }

    /** 下载并落盘版本 JSON（镜像优先，失败回落官方）。 */
    public static File fetchJson(String versionId, String jsonUrl, GamePaths paths, Mirror mirror,
                                 ProgressListener listener) throws IOException {
        File dest = paths.versionJson(versionId);
        Exception last = null;
        for (String url : mirror.candidates(jsonUrl, true)) {
            try {
                byte[] bytes = Http.getBytes(url, 32 << 20);
                String text = new String(bytes, "UTF-8");
                Json.parseObject(text); // 先验证可解析，避免把错误页写进磁盘
                File parent = dest.getParentFile();
                if (parent != null) parent.mkdirs();
                FileOutputStream out = new FileOutputStream(dest);
                out.write(bytes);
                out.close();
                if (listener != null) listener.onLog("版本详情节已保存：" + dest);
                return dest;
            } catch (Exception e) {
                last = e;
                if (listener != null) listener.onLog("版本详情下载失败（" + url + "）：" + e.getMessage());
            }
        }
        if (dest.isFile()) {
            if (listener != null) listener.onLog("使用已缓存的版本详情：" + dest);
            return dest;
        }
        throw last instanceof IOException ? (IOException) last : new IOException(String.valueOf(last));
    }

    /** 该版本实际使用的客户端 jar（考虑 jar 字段覆盖）。 */
    public File clientJar(GamePaths paths) {
        String jarId = jar != null && !jar.isEmpty() ? jar : id;
        return paths.versionJar(jarId);
    }

    public List<String> allLibraryKeys() {
        LinkedHashSet<String> set = new LinkedHashSet<String>();
        for (Library l : libraries) set.add(l.name);
        return new ArrayList<String>(set);
    }

    static String readText(File f) throws IOException {
        return new String(readBytes(f), "UTF-8");
    }

    static byte[] readBytes(File f) throws IOException {
        java.io.FileInputStream in = new java.io.FileInputStream(f);
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[64 * 1024];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return out.toByteArray();
    }
}
