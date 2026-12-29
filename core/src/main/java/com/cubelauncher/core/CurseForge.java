package com.cubelauncher.core;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * CurseForge 接入位。官方 API 需要 Key（设置里填入后自动启用），
 * 没有 Key 时只提供网页检索链接，不做任何越权抓取。
 */
public final class CurseForge {

    public static final String API = "https://api.curseforge.com/v1";
    public static final int GAME_MINECRAFT = 432;
    public static final int CLASS_MODS = 6;

    public static final class Mod {
        public final long id;
        public final String name;
        public final String summary;
        public final long downloads;
        public final String websiteUrl;

        Mod(long id, String name, String summary, long downloads, String websiteUrl) {
            this.id = id;
            this.name = name;
            this.summary = summary;
            this.downloads = downloads;
            this.websiteUrl = websiteUrl;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public static final class MissingKeyException extends IOException {
        public MissingKeyException(String msg) {
            super(msg);
        }
    }

    private CurseForge() {
    }

    public static String webSearchUrl(String query) {
        try {
            return "https://www.curseforge.com/minecraft/search?search="
                    + java.net.URLEncoder.encode(query == null ? "" : query, "UTF-8");
        } catch (Exception e) {
            return "https://www.curseforge.com/minecraft/search";
        }
    }

    public static List<Mod> search(String apiKey, String query, String gameVersion, String loader)
            throws IOException {
        requireKey(apiKey);
        int loaderType = loaderType(loader);
        StringBuilder url = new StringBuilder(API).append("/mods/search?gameId=").append(GAME_MINECRAFT)
                .append("&classId=").append(CLASS_MODS)
                .append("&sortField=2&sortOrder=desc&pageSize=20")
                .append("&searchFilter=").append(java.net.URLEncoder.encode(query == null ? "" : query, "UTF-8"));
        if (gameVersion != null && !gameVersion.isEmpty()) url.append("&gameVersion=").append(gameVersion);
        if (loaderType > 0) url.append("&modLoaderType=").append(loaderType);

        Map<String, String> headers = new HashMap<String, String>();
        headers.put("x-api-key", apiKey);
        String text = new String(Http.getBytes(url.toString(), headers, 8 << 20), "UTF-8");
        Map<String, Object> root = Json.parseObject(text);
        List<Mod> out = new ArrayList<Mod>();
        for (Object o : Json.arr(root.get("data"))) {
            Map<String, Object> m = Json.obj(o);
            out.add(new Mod(
                    Json.num(m, "id", 0),
                    Json.str(m, "name", ""),
                    Json.str(m, "summary", ""),
                    Json.num(m, "downloadCount", 0),
                    Json.str(m, "links", null) == null ? "" : String.valueOf(Json.obj(m.get("links")).get("websiteUrl"))
            ));
        }
        return out;
    }

    /** 取某个模组在指定游戏版本/加载器下最新的文件并下载到 mods 目录。 */
    public static File installLatest(String apiKey, long modId, String gameVersion, String loader,
                                     File modsDir, ProgressListener listener) throws IOException {
        requireKey(apiKey);
        StringBuilder url = new StringBuilder(API).append("/mods/").append(modId).append("/files?pageSize=20");
        if (gameVersion != null && !gameVersion.isEmpty()) url.append("&gameVersion=").append(gameVersion);
        int lt = loaderType(loader);
        if (lt > 0) url.append("&modLoaderType=").append(lt);
        Map<String, String> headers = new HashMap<String, String>();
        headers.put("x-api-key", apiKey);
        String text = new String(Http.getBytes(url.toString(), headers, 8 << 20), "UTF-8");
        List<Object> files = Json.arr(Json.parseObject(text).get("data"));
        if (files.isEmpty()) throw new IOException("CurseForge 没有匹配的文件");
        Map<String, Object> f = Json.obj(files.get(0));
        String downloadUrl = Json.str(f, "downloadUrl");
        String fileName = Json.str(f, "fileName", "mod.jar");
        if (downloadUrl == null || downloadUrl.isEmpty()) {
            throw new IOException("该文件不允许第三方直接下载，请在网页中手动获取：" + webSearchUrl(fileName));
        }
        if (!modsDir.isDirectory()) modsDir.mkdirs();
        File dest = new File(modsDir, fileName);
        String sha1 = Json.str(f, "hashes", null);
        Http.download(downloadUrl, dest, null, Json.num(f, "fileLength", -1), listener, "模组 " + fileName);
        return dest;
    }

    private static void requireKey(String key) throws MissingKeyException {
        if (key == null || key.trim().isEmpty()) {
            throw new MissingKeyException("CurseForge 需要 API Key：请在设置里填入，或先用 Modrinth / 网页检索");
        }
    }

    public static int loaderType(String loader) {
        if (loader == null) return 0;
        if ("forge".equals(loader)) return 1;
        if ("fabric".equals(loader)) return 4;
        if ("quilt".equals(loader)) return 5;
        if ("neoforge".equals(loader)) return 6;
        return 0;
    }
}
