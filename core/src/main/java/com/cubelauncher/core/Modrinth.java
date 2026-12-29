package com.cubelauncher.core;

import java.io.File;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Modrinth 模组搜索、详情、版本枚举与下载（公开 API，无需 Key）。 */
public final class Modrinth {

    public static final String API = "https://api.modrinth.com/v2";

    public static final class Hit {
        public final String projectId;
        public final String slug;
        public final String title;
        public final String description;
        public final long downloads;
        public final String iconUrl;
        public final List<String> categories;
        public final String latestVersion;
        public final String projectType;
        public final String author;

        Hit(String projectId, String slug, String title, String description, long downloads,
            String iconUrl, List<String> categories, String latestVersion, String projectType, String author) {
            this.projectId = projectId;
            this.slug = slug;
            this.title = title;
            this.description = description;
            this.downloads = downloads;
            this.iconUrl = iconUrl;
            this.categories = categories;
            this.latestVersion = latestVersion;
            this.projectType = projectType;
            this.author = author;
        }

        public String idOrSlug() {
            return slug == null || slug.isEmpty() ? projectId : slug;
        }

        @Override
        public String toString() {
            return title;
        }
    }

    /** 项目详情（/project/{id}）。 */
    public static final class Project {
        public final String id;
        public final String slug;
        public final String title;
        public final String description;
        public final String body;
        public final String iconUrl;
        public final String licenseName;
        public final String licenseId;
        public final String sourceUrl;
        public final String issuesUrl;
        public final String wikiUrl;
        public final String discordUrl;
        public final String projectType;
        public final long downloads;
        public final long followers;
        public final List<String> categories;
        public final List<String> gallery;
        public final List<String> gameVersions;
        public final String clientSide;
        public final String serverSide;
        public final String updated;

        Project(String id, String slug, String title, String description, String body, String iconUrl,
                String licenseName, String licenseId, String sourceUrl, String issuesUrl, String wikiUrl,
                String discordUrl, String projectType, long downloads, long followers, List<String> categories,
                List<String> gallery, List<String> gameVersions, String clientSide, String serverSide,
                String updated) {
            this.id = id;
            this.slug = slug;
            this.title = title;
            this.description = description;
            this.body = body;
            this.iconUrl = iconUrl;
            this.licenseName = licenseName;
            this.licenseId = licenseId;
            this.sourceUrl = sourceUrl;
            this.issuesUrl = issuesUrl;
            this.wikiUrl = wikiUrl;
            this.discordUrl = discordUrl;
            this.projectType = projectType;
            this.downloads = downloads;
            this.followers = followers;
            this.categories = categories;
            this.gallery = gallery;
            this.gameVersions = gameVersions;
            this.clientSide = clientSide;
            this.serverSide = serverSide;
            this.updated = updated;
        }

        public String webUrl() {
            String t = projectType == null || projectType.isEmpty() ? "mod" : projectType;
            return "https://modrinth.com/" + t + "/" + (slug == null || slug.isEmpty() ? id : slug);
        }
    }

    public static final class FileInfo {
        public final String url;
        public final String filename;
        public final String sha1;
        public final long size;
        public final boolean primary;

        FileInfo(String url, String filename, String sha1, long size, boolean primary) {
            this.url = url;
            this.filename = filename;
            this.sha1 = sha1;
            this.size = size;
            this.primary = primary;
        }
    }

    public static final class VersionInfo {
        public final String id;
        public final String name;
        public final String versionNumber;
        public final String versionType;
        public final String datePublished;
        public final String changelog;
        public final long downloads;
        public final List<String> gameVersions;
        public final List<String> loaders;
        public final List<FileInfo> files;
        public final int dependencyCount;

        VersionInfo(String id, String name, String versionNumber, String versionType, String datePublished,
                    String changelog, long downloads, List<String> gameVersions, List<String> loaders,
                    List<FileInfo> files, int dependencyCount) {
            this.id = id;
            this.name = name;
            this.versionNumber = versionNumber;
            this.versionType = versionType;
            this.datePublished = datePublished;
            this.changelog = changelog;
            this.downloads = downloads;
            this.gameVersions = gameVersions;
            this.loaders = loaders;
            this.files = files;
            this.dependencyCount = dependencyCount;
        }

        public FileInfo primaryFile() {
            for (FileInfo f : files) if (f.primary) return f;
            return files.isEmpty() ? null : files.get(0);
        }

        public String typeLabel() {
            if ("release".equals(versionType)) return "正式版";
            if ("beta".equals(versionType)) return "测试版";
            if ("alpha".equals(versionType)) return "内测版";
            return versionType == null ? "" : versionType;
        }

        public String dateText() {
            if (datePublished == null || datePublished.length() < 10) return datePublished == null ? "" : datePublished;
            return datePublished.substring(0, 10);
        }

        @Override
        public String toString() {
            return (name == null || name.isEmpty() ? versionNumber : name) + "  ·  " + join(loaders, "/");
        }
    }

    private Modrinth() {
    }

    public static List<Hit> search(String query, String gameVersion, String loader, int limit)
            throws IOException {
        StringBuilder url = new StringBuilder(API).append("/search?limit=").append(Math.max(1, Math.min(50, limit)))
                .append("&index=relevance&query=").append(enc(query == null ? "" : query));
        List<String> facets = new ArrayList<String>();
        facets.add("[\"project_type:mod\"]");
        if (gameVersion != null && !gameVersion.isEmpty()) {
            facets.add("[\"versions:" + gameVersion + "\"]");
        }
        if (loader != null && !loader.isEmpty() && !"any".equals(loader)) {
            if ("fabric".equals(loader)) facets.add("[\"categories:fabric\"]");
            else if ("forge".equals(loader)) facets.add("[\"categories:forge\"]");
            else if ("neoforge".equals(loader)) facets.add("[\"categories:neoforge\"]");
            else if ("quilt".equals(loader)) facets.add("[\"categories:quilt\"]");
        }
        url.append("&facets=").append(enc("[" + join(facets, ",") + "]"));
        String text = Http.getText(url.toString());
        Map<String, Object> root = Json.parseObject(text);
        List<Hit> out = new ArrayList<Hit>();
        for (Object o : Json.arr(root.get("hits"))) {
            Map<String, Object> m = Json.obj(o);
            List<String> cats = new ArrayList<String>();
            for (Object c : Json.arr(m.get("categories"))) cats.add(String.valueOf(c));
            out.add(new Hit(
                    Json.str(m, "project_id", ""),
                    Json.str(m, "slug", ""),
                    Json.str(m, "title", ""),
                    Json.str(m, "description", ""),
                    Json.num(m, "downloads", 0),
                    Json.str(m, "icon_url"),
                    cats,
                    Json.str(m, "latest_version"),
                    Json.str(m, "project_type", "mod"),
                    Json.str(m, "author", "")
            ));
        }
        return out;
    }

    /** 读取项目详情（简介正文、图标、画廊图片、许可等）。 */
    public static Project project(String idOrSlug) throws IOException {
        String text = Http.getText(API + "/project/" + enc(idOrSlug));
        Map<String, Object> m = Json.parseObject(text);
        List<String> cats = new ArrayList<String>();
        for (Object c : Json.arr(m.get("categories"))) cats.add(String.valueOf(c));
        List<String> gallery = new ArrayList<String>();
        for (Object g : Json.arr(m.get("gallery"))) {
            Map<String, Object> gm = Json.obj(g);
            String raw = Json.str(gm, "raw_url");   // 原图，预览更清晰
            String url = Json.str(gm, "url");
            String pick = raw.startsWith("http") ? raw : url;
            if (!pick.isEmpty()) gallery.add(pick);
        }
        List<String> games = new ArrayList<String>();
        for (Object g : Json.arr(m.get("game_versions"))) games.add(String.valueOf(g));
        Map<String, Object> lic = Json.obj(m.get("license"));
        String licId = Json.str(lic, "id", "");
        String licName = Json.str(lic, "name", "");
        if (licName.isEmpty() && !licId.isEmpty()) {
            licName = licId.startsWith("LicenseRef-") ? licId.substring("LicenseRef-".length()) : licId;
        }
        return new Project(
                Json.str(m, "id", ""),
                Json.str(m, "slug", ""),
                Json.str(m, "title", ""),
                Json.str(m, "description", ""),
                Json.str(m, "body", ""),
                Json.str(m, "icon_url"),
                licName,
                licId,
                Json.str(m, "source_url", ""),
                Json.str(m, "issues_url", ""),
                Json.str(m, "wiki_url", ""),
                Json.str(m, "discord_url", ""),
                Json.str(m, "project_type", "mod"),
                Json.num(m, "downloads", 0),
                Json.num(m, "followers", 0),
                cats, gallery, games,
                Json.str(m, "client_side", ""),
                Json.str(m, "server_side", ""),
                Json.str(m, "updated", "")
        );
    }

    /** 全部版本（服务端按发布时间倒序返回）。 */
    public static List<VersionInfo> allVersions(String projectIdOrSlug) throws IOException {
        return versions(projectIdOrSlug, null, null);
    }

    public static List<VersionInfo> versions(String projectIdOrSlug, String gameVersion, String loader)
            throws IOException {
        StringBuilder url = new StringBuilder(API).append("/project/").append(enc(projectIdOrSlug)).append("/version?");
        boolean first = true;
        if (gameVersion != null && !gameVersion.isEmpty()) {
            url.append("game_versions=").append(enc("[\"" + gameVersion + "\"]"));
            first = false;
        }
        if (loader != null && !loader.isEmpty() && !"any".equals(loader)) {
            if (!first) url.append('&');
            url.append("loaders=").append(enc("[\"" + loader + "\"]"));
        }
        String text = Http.getText(url.toString());
        List<VersionInfo> out = new ArrayList<VersionInfo>();
        for (Object o : Json.arr(Json.parse(text))) {
            Map<String, Object> m = Json.obj(o);
            List<String> gv = new ArrayList<String>();
            for (Object x : Json.arr(m.get("game_versions"))) gv.add(String.valueOf(x));
            List<String> ld = new ArrayList<String>();
            for (Object x : Json.arr(m.get("loaders"))) ld.add(String.valueOf(x));
            List<FileInfo> files = new ArrayList<FileInfo>();
            for (Object x : Json.arr(m.get("files"))) {
                Map<String, Object> f = Json.obj(x);
                files.add(new FileInfo(
                        Json.str(f, "url"),
                        Json.str(f, "filename", "mod.jar"),
                        Json.str(Json.obj(f.get("hashes")), "sha1"),
                        Json.num(f, "size", -1),
                        Json.bool(f, "primary", false)
                ));
            }
            out.add(new VersionInfo(
                    Json.str(m, "id", ""),
                    Json.str(m, "name", ""),
                    Json.str(m, "version_number", ""),
                    Json.str(m, "version_type", "release"),
                    Json.str(m, "date_published", ""),
                    Json.str(m, "changelog", ""),
                    Json.num(m, "downloads", 0),
                    gv, ld, files, Json.arr(m.get("dependencies")).size()
            ));
        }
        return out;
    }

    /** 下载指定版本的主文件到 mods 目录。 */
    public static File installVersion(VersionInfo v, File modsDir, ProgressListener listener) throws IOException {
        FileInfo f = v == null ? null : v.primaryFile();
        if (f == null) throw new IOException("该版本没有可下载文件");
        return install(f, modsDir, listener);
    }

    /** 下载模组到 mods 目录，返回落盘文件。 */
    public static File install(FileInfo file, File modsDir, ProgressListener listener) throws IOException {
        if (!modsDir.isDirectory() && !modsDir.mkdirs() && !modsDir.isDirectory()) {
            throw new IOException("无法创建 mods 目录 " + modsDir);
        }
        File dest = new File(modsDir, file.filename);
        if (dest.isFile() && (file.size <= 0 || dest.length() == file.size)) {
            if (listener != null) listener.onLog("已存在，跳过：" + dest.getName());
            return dest;
        }
        if (listener != null) listener.onLog("下载模组：" + file.filename);
        Http.download(file.url, dest, file.sha1, file.size, listener, "模组 " + file.filename);
        return dest;
    }

    public static List<File> installedMods(File modsDir) {
        List<File> out = new ArrayList<File>();
        File[] files = modsDir.listFiles();
        if (files == null) return out;
        for (File f : files) {
            String n = f.getName().toLowerCase();
            if (n.endsWith(".jar") || n.endsWith(".jar.disabled")) out.add(f);
        }
        return out;
    }

    public static String join(List<String> items, String sep) {
        StringBuilder sb = new StringBuilder();
        for (String s : items) {
            if (sb.length() > 0) sb.append(sep);
            sb.append(s);
        }
        return sb.toString();
    }

    private static String enc(String s) {
        try {
            return URLEncoder.encode(s == null ? "" : s, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            return "";
        }
    }
}
