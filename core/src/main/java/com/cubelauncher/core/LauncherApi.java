package com.cubelauncher.core;

import java.io.File;
import java.io.IOException;
import java.util.List;

/** 供桌面端与手机端共用的门面：把清单、安装、启动、模组串成一条线。 */
public final class LauncherApi {

    private final File settingsFile;
    public Settings settings;
    private Manifest manifest;

    public LauncherApi(File settingsFile) {
        this.settingsFile = settingsFile;
        this.settings = Settings.load(settingsFile);
    }

    public File settingsFile() {
        return settingsFile;
    }

    public void saveSettings() {
        settings.save(settingsFile);
    }

    public GamePaths paths() {
        return settings.paths();
    }

    public Mirror mirror() {
        return settings.resolveMirror();
    }

    public Manifest manifest() {
        return manifest;
    }

    /** 拉取（或复用）全量版本清单。refresh=true 时强制重拉。 */
    public Manifest manifest(boolean refresh, ProgressListener listener) throws IOException {
        if (manifest != null && !refresh) return manifest;
        GamePaths p = paths();
        p.ensureBaseDirs();
        manifest = Manifest.fetch(mirror(), p.metaCacheDir(), listener);
        return manifest;
    }

    public Installer installer(ProgressListener listener) {
        return new Installer(paths(), mirror(), settings.allowOfficialFallback, settings.threads, listener);
    }

    public Installer.Result install(String versionId, ProgressListener listener) throws IOException {
        Manifest m = manifest(false, listener);
        Installer.Result r = installer(listener).install(m, versionId);
        if (r.ok) {
            settings.selectedVersion = versionId;
            saveSettings();
        }
        return r;
    }

    public List<JavaRuntime.Jvm> javaList() {
        return JavaRuntime.detect(paths(), settings.javaPath);
    }

    /** 已安装（含派生版本）的版本 id 列表。 */
    public List<String> installedVersions() {
        List<String> out = new java.util.ArrayList<String>();
        File[] dirs = paths().versionsDir().listFiles();
        if (dirs == null) return out;
        for (File d : dirs) {
            if (d.isDirectory() && new File(d, d.getName() + ".json").isFile()) out.add(d.getName());
        }
        java.util.Collections.sort(out);
        return out;
    }

    public Launch.Plan plan(String versionId, int width, int height, ProgressListener listener)
            throws IOException {
        Manifest m = manifest(false, listener);
        VersionMeta meta = installer(listener).resolve(m, versionId);
        int required = (int) Math.max(8, meta.javaMajor);
        List<JavaRuntime.Jvm> list = javaList();
        JavaRuntime.Jvm java = JavaRuntime.pick(list, required);
        if (java == null) {
            throw new IOException("没有找到 Java " + required + "+，请安装 JRE 或在设置里指定 java 路径");
        }
        Auth.Session session = Auth.offline(settings.username);
        return Launch.build(meta, paths(), session, java, settings.maxMemoryMb, width, height);
    }

    public Process launch(String versionId, int width, int height, ProgressListener listener)
            throws IOException {
        Launch.Plan plan = plan(versionId, width, height, listener);
        if (listener != null) listener.onLog("启动命令：" + plan.preview());
        return Launch.start(plan);
    }

    public List<FabricInstaller.Loader> fabricLoaders(String gameVersion) throws IOException {
        return FabricInstaller.listLoaders(mirror(), gameVersion);
    }

    /** 安装 Fabric 派生版本并返回其 id。 */
    public String installFabric(String gameVersion, String loaderVersion, ProgressListener listener)
            throws IOException {
        String id = FabricInstaller.installProfile(mirror(), paths(), gameVersion, loaderVersion, listener);
        install(id, listener);
        return id;
    }

    public List<Modrinth.Hit> searchMods(String query, String gameVersion, String loader)
            throws IOException {
        return Modrinth.search(query, gameVersion, loader, 24);
    }

    public File installMod(String projectId, String gameVersion, String loader, ProgressListener listener)
            throws IOException {
        List<Modrinth.VersionInfo> versions = Modrinth.versions(projectId, gameVersion, loader);
        if (versions.isEmpty()) throw new IOException("该模组没有适配 " + gameVersion + " / " + loader + " 的版本");
        Modrinth.FileInfo f = versions.get(0).primaryFile();
        if (f == null) throw new IOException("该版本没有可下载文件");
        return Modrinth.install(f, paths().modsDir(), listener);
    }

    // ------------------------------------------------------------------
    // 模组详情 / 图片 / 翻译
    // ------------------------------------------------------------------

    public Modrinth.Project modProject(String idOrSlug) throws IOException {
        return Modrinth.project(idOrSlug);
    }

    public List<Modrinth.VersionInfo> modVersions(String idOrSlug) throws IOException {
        return Modrinth.allVersions(idOrSlug);
    }

    /** 下载指定版本（详情页里选中的那一条）。 */
    public File installModVersion(Modrinth.VersionInfo v, ProgressListener listener) throws IOException {
        return Modrinth.installVersion(v, paths().modsDir(), listener);
    }

    /** 应用私有目录（设置、缓存所在）。 */
    public File appDir() {
        return settingsFile != null && settingsFile.getParentFile() != null
                ? settingsFile.getParentFile() : new File(System.getProperty("user.home", "."), ".cubelauncher");
    }

    public File imageCacheDir() {
        return new File(appDir(), "cache/img");
    }

    public File translationCacheDir() {
        return new File(appDir(), "cache/translation");
    }

    /** 拉取图标 / 画廊图片（带磁盘缓存）。 */
    public byte[] image(String url) throws IOException {
        return ImageStore.get(url, imageCacheDir());
    }

    /** 转成 PNG 的图片（桌面端无法直接解 WebP 时用）。 */
    public byte[] imagePng(String url, int maxSize) throws IOException {
        return ImageStore.png(url, imageCacheDir(), maxSize);
    }

    public boolean canUseMicrosoftTranslator() {
        return true; // 无 Key 时走 Edge 免费通道，失败会给出明确提示
    }

    /** 微软翻译：详情正文 → 中文（带缓存）。 */
    public String translateToChinese(String markdown) throws IOException {
        return Translator.cachedTranslateMarkdown(markdown, settings.translatorKey, settings.translatorRegion,
                translationCacheDir());
    }

    public boolean hasTranslatorKey() {
        return Translator.hasKey(settings.translatorKey);
    }
}
