package com.cubelauncher.core;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fabric 安装：从 Fabric Meta 取加载器列表与 profile JSON，落盘成
 * versions/fabric-loader-&lt;loader&gt;-&lt;game&gt;/ 下的派生版本，随后走通用安装流水线。
 */
public final class FabricInstaller {

    public static final String META = "https://meta.fabricmc.net";

    public static final class Loader {
        public final String version;
        public final boolean stable;
        public final String gameVersion;

        public Loader(String version, boolean stable, String gameVersion) {
            this.version = version;
            this.stable = stable;
            this.gameVersion = gameVersion;
        }

        @Override
        public String toString() {
            return "Fabric " + version + (stable ? "（稳定）" : "");
        }
    }

    private FabricInstaller() {
    }

    public static List<Loader> listLoaders(Mirror mirror, String gameVersion) throws IOException {
        String url = META + "/v2/versions/loader/" + gameVersion;
        String text = fetch(mirror, url, "Fabric 加载器列表");
        List<Loader> out = new ArrayList<Loader>();
        for (Object o : Json.arr(Json.parse(text))) {
            Map<String, Object> m = Json.obj(o);
            Map<String, Object> loader = Json.obj(m.get("loader"));
            String v = Json.str(loader, "version");
            if (v == null) continue;
            out.add(new Loader(v, Json.bool(loader, "stable", false), gameVersion));
        }
        return out;
    }

    /** 下载 profile JSON 并返回派生版本 id（可直接交给 Installer.install）。 */
    public static String installProfile(Mirror mirror, GamePaths paths, String gameVersion,
                                        String loaderVersion, ProgressListener listener) throws IOException {
        String profileId = "fabric-loader-" + loaderVersion + "-" + gameVersion;
        String url = META + "/v2/versions/loader/" + gameVersion + "/" + loaderVersion + "/profile/json";
        if (listener != null) listener.onLog("获取 Fabric profile：" + url);
        String text = fetch(mirror, url, "Fabric profile");
        Map<String, Object> m = Json.parseObject(text);
        String id = Json.str(m, "id", profileId);
        // 确保 inheritsFrom 指向原版版本
        if (Json.str(m, "inheritsFrom") == null) m.put("inheritsFrom", gameVersion);

        Map<String, Object> libs = new LinkedHashMap<String, Object>();
        List<Object> libraries = new ArrayList<Object>();
        for (Object o : Json.arr(m.get("libraries"))) {
            Map<String, Object> lib = Json.obj(o);
            String name = Json.str(lib, "name");
            if (name == null) continue;
            if (libs.containsKey(name)) continue;
            libs.put(name, lib);
            // Fabric Meta 的库条目可能只有 name + url，补全 downloads.artifact 让通用安装器能用
            Map<String, Object> downloads = Json.obj(lib.get("downloads"));
            if (Json.obj(downloads.get("artifact")).isEmpty()) {
                String base = Json.str(lib, "url", "https://maven.fabricmc.net/");
                if (!base.endsWith("/")) base = base + "/";
                String p = Library.mavenPath(name);
                Map<String, Object> art = new LinkedHashMap<String, Object>();
                art.put("path", p);
                art.put("url", base + p);
                downloads.put("artifact", art);
                lib.put("downloads", downloads);
            }
            libraries.add(lib);
        }
        m.put("libraries", libraries);

        File dir = paths.versionDir(id);
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
            throw new IOException("无法创建版本目录 " + dir);
        }
        File json = new File(dir, id + ".json");
        FileOutputStream out = new FileOutputStream(json);
        out.write(Json.stringify(m).getBytes("UTF-8"));
        out.close();
        if (listener != null) listener.onLog("Fabric 派生版本已写入：" + json);
        return id;
    }

    private static String fetch(Mirror mirror, String url, String what) throws IOException {
        IOException last = null;
        for (String u : mirror.candidates(url, true)) {
            try {
                return Http.getText(u);
            } catch (IOException e) {
                last = e;
            }
        }
        throw last != null ? last : new IOException(what + " 获取失败");
    }
}
