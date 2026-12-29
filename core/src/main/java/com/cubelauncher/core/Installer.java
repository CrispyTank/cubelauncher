package com.cubelauncher.core;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * 安装流水线：版本 JSON → 客户端 jar / 库 / 原生库 / 资源索引 / 资源对象 / 日志配置，
 * 全部走「镜像优先、SHA-1 校验、失败回落官方」。
 */
public final class Installer {

    private final GamePaths paths;
    private final Mirror mirror;
    private final boolean fallbackOfficial;
    private final int threads;
    private final ProgressListener listener;
    private Rules rulesOverride;

    public Installer(GamePaths paths, Mirror mirror, boolean fallbackOfficial, int threads,
                     ProgressListener listener) {
        this.paths = paths;
        this.mirror = mirror == null ? Mirror.OFFICIAL : mirror;
        this.fallbackOfficial = fallbackOfficial;
        this.threads = threads <= 0 ? 8 : threads;
        this.listener = listener == null ? new ProgressListener.Adapter() : listener;
    }

    /** 手机端等场景可指定自定义平台规则（例如 android/aarch64）。 */
    public Installer withRules(Rules rules) {
        this.rulesOverride = rules;
        return this;
    }

    public GamePaths paths() {
        return paths;
    }

    public Mirror mirror() {
        return mirror;
    }

    // ------------------------------------------------------------------
    // 版本元数据解析（含 inheritsFrom 递归）
    // ------------------------------------------------------------------

    public VersionMeta resolve(Manifest manifest, String versionId) throws IOException {
        VersionMeta child = null;
        Manifest.Entry entry = manifest == null ? null : manifest.find(versionId);
        File localJson = paths.versionJson(versionId);
        if (entry != null && entry.url != null) {
            try {
                File json = VersionMeta.fetchJson(versionId, entry.url, paths, mirror, listener);
                child = VersionMeta.load(json);
            } catch (IOException e) {
                listener.onLog("拉取 " + versionId + " 详情失败：" + e.getMessage());
            }
        }
        if (child == null) {
            if (!localJson.isFile()) throw new IOException("找不到版本 " + versionId + " 的元数据（本地无缓存）");
            child = VersionMeta.load(localJson);
            listener.onLog("使用本地版本元数据：" + localJson);
        }
        if (child.inheritsFrom == null || child.inheritsFrom.isEmpty()) return child;

        VersionMeta parent = resolve(manifest, child.inheritsFrom);
        VersionMeta merged = child.merge(parent);
        // 子版本自身没有客户端 jar 时，jar 实际来自父版本目录
        if ((child.clientUrl == null || child.clientUrl.isEmpty())
                && (child.jar == null || child.jar.isEmpty())) {
            merged.jar = parent.id;
        }
        return merged;
    }

    // ------------------------------------------------------------------
    // 安装
    // ------------------------------------------------------------------

    public static final class Result {
        public final VersionMeta meta;
        public final List<String> failures = new ArrayList<String>();
        public int files = 0;
        public boolean ok;

        Result(VersionMeta meta) {
            this.meta = meta;
        }
    }

    public Result install(Manifest manifest, String versionId) throws IOException {
        paths.ensureBaseDirs();
        listener.onLog("=== 开始安装 " + versionId + "（源：" + mirror.name + "）===");
        VersionMeta meta = resolve(manifest, versionId);
        Result result = new Result(meta);

        // 1. 客户端 jar + 库 + 原生库 + 资源索引 + 日志配置
        List<DownloadTask> first = new ArrayList<DownloadTask>();
        if (meta.clientUrl != null && !meta.clientUrl.isEmpty()) {
            first.add(new DownloadTask(meta.id + " 客户端 jar", meta.clientUrl, meta.clientJar(paths),
                    meta.clientSha1, meta.clientSize));
        } else {
            listener.onLog("警告：该版本未声明客户端 jar 下载地址（可能是派生版本），将复用父版本 jar");
        }

        Rules rules = rulesOverride != null ? rulesOverride : Rules.desktop(features(false));
        Map<String, File> nativesJars = new LinkedHashMap<String, File>();
        for (Library lib : meta.libraries) {
            if (!lib.allowed(rules)) continue;
            Library.Artifact a = lib.artifact();
            if (a != null && a.path != null) {
                File dest = new File(paths.librariesDir(), a.path);
                if (lib.localOnly) {
                    // 本地专用库（如 WE Loader 的 -javaagent jar）：不下载，只校验本地文件
                    if (!dest.isFile()) {
                        result.failures.add("缺少本地库 " + lib.name + "（" + a.path + "）");
                        listener.onFileFailed(lib.name, "版本清单未提供下载地址，且本地文件不存在");
                    } else if (a.sha1 != null && !a.sha1.isEmpty()
                            && !a.sha1.equalsIgnoreCase(Http.sha1Of(dest))) {
                        result.failures.add("本地库校验失败 " + lib.name);
                        listener.onFileFailed(lib.name, "SHA-1 与版本清单不一致");
                    }
                } else {
                    first.add(new DownloadTask("库 " + lib.name, a.url, dest, a.sha1, a.size));
                }
            }
            Library.Artifact n = lib.nativeArtifact(rules.osName, rules.osArch);
            if (n != null) {
                File jar = new File(paths.librariesDir(), n.path);
                nativesJars.put(jar.getAbsolutePath(), jar);
                first.add(new DownloadTask("原生库 " + lib.name + " (" + n.classifier + ")", n.url, jar,
                        n.sha1, n.size));
            }
        }

        File assetIndexFile = null;
        if (meta.assetIndexUrl != null && !meta.assetIndexUrl.isEmpty() && meta.assetIndexId != null) {
            assetIndexFile = new File(paths.assetIndexesDir(), meta.assetIndexId + ".json");
            first.add(new DownloadTask("资源索引 " + meta.assetIndexId, meta.assetIndexUrl, assetIndexFile,
                    meta.assetIndexSha1, meta.assetIndexSize));
        }
        File logConfig = null;
        if (meta.logFileUrl != null && meta.logFileId != null) {
            logConfig = new File(paths.logConfigsDir(), meta.logFileId);
            first.add(new DownloadTask("日志配置 " + meta.logFileId, meta.logFileUrl, logConfig,
                    meta.logFileSha1, meta.logFileSize));
        }

        DownloadTask.Runner runner = new DownloadTask.Runner(mirror, fallbackOfficial, threads, listener);
        long before = countBytes(first);
        List<String> firstFailures = runner.run(first);
        result.failures.addAll(firstFailures);
        result.files += first.size();

        boolean criticalFailed = false;
        for (String f : firstFailures) {
            if (f.startsWith(meta.id + " 客户端 jar")) criticalFailed = true;
        }
        if (criticalFailed) {
            result.ok = false;
            listener.onLog("客户端 jar 下载失败，安装中止");
            saveState(result, false);
            return result;
        }

        // 2. 资源对象
        if (assetIndexFile != null && assetIndexFile.isFile()) {
            try {
                Map<String, Object> index = Assets.loadIndex(assetIndexFile);
                long total = Assets.totalSize(index);
                listener.onLog("资源索引 " + meta.assetIndexId + " 共 " + Json.obj(index.get("objects")).size()
                        + " 个对象，约 " + DownloadTask.Human.bytes(total));
                List<DownloadTask> assetTasks = Assets.tasks(index, paths);
                if (!assetTasks.isEmpty()) {
                    result.failures.addAll(runner.run(assetTasks));
                    result.files += assetTasks.size();
                }
                Assets.mapLegacy(index, paths, meta.assetIndexId, meta.assetVirtual, meta.assetMapToResources,
                        listener);
            } catch (Exception e) {
                result.failures.add("资源索引解析失败: " + e.getMessage());
                listener.onLog("资源索引解析失败：" + e.getMessage());
            }
        }

        // 3. 解压原生库
        File nativesDir = paths.nativesDir(meta.id);
        extractNatives(nativesJars.values(), nativesDir, rules, listener);

        // 4. 写安装标记
        result.ok = result.failures.isEmpty();
        saveState(result, result.ok);
        listener.onLog("=== 安装结束：" + (result.ok ? "成功" : "有 " + result.failures.size() + " 项失败")
                + "，共处理 " + result.files + " 个文件 ===");
        listener.onLog("下载体积约 " + DownloadTask.Human.bytes(before));
        return result;
    }

    private static Map<String, Boolean> features(boolean customResolution) {
        Map<String, Boolean> f = new HashMap<String, Boolean>();
        f.put("is_demo_user", false);
        f.put("has_custom_resolution", customResolution);
        f.put("has_quick_plays_support", false);
        f.put("is_quick_play_singleplayer", false);
        f.put("is_quick_play_multiplayer", false);
        f.put("is_quick_play_realms", false);
        return f;
    }

    private static long countBytes(List<DownloadTask> tasks) {
        long total = 0;
        for (DownloadTask t : tasks) total += Math.max(0, t.size);
        return total;
    }

    private void saveState(Result r, boolean ok) {
        try {
            Map<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("id", r.meta.id);
            m.put("installed", ok);
            m.put("installedAt", System.currentTimeMillis());
            m.put("mirror", mirror.id);
            m.put("files", r.files);
            m.put("failures", r.failures);
            File f = new File(paths.versionDir(r.meta.id), "cubelauncher-installed.json");
            File parent = f.getParentFile();
            if (parent != null) parent.mkdirs();
            FileOutputStream out = new FileOutputStream(f);
            out.write(Json.stringify(m).getBytes("UTF-8"));
            out.close();
        } catch (IOException ignored) {
        }
    }

    // ------------------------------------------------------------------
    // 原生库解压
    // ------------------------------------------------------------------

    public static int extractNatives(Iterable<File> jars, File nativesDir, Rules rules,
                                     ProgressListener listener) {
        if (!nativesDir.isDirectory() && !nativesDir.mkdirs() && !nativesDir.isDirectory()) return 0;
        int count = 0;
        for (File jar : jars) {
            if (!jar.isFile()) continue;
            ZipFile zip = null;
            try {
                zip = new ZipFile(jar);
                Enumeration<? extends ZipEntry> en = zip.entries();
                while (en.hasMoreElements()) {
                    ZipEntry e = en.nextElement();
                    if (e.isDirectory()) continue;
                    String name = e.getName().replace('\\', '/');
                    if (name.startsWith("META-INF/") || name.endsWith(".class") || name.endsWith(".git")
                            || name.endsWith(".sha1")) {
                        continue;
                    }
                    File out = new File(nativesDir, name);
                    if (out.isFile() && out.length() == e.getSize()) continue;
                    File parent = out.getParentFile();
                    if (parent != null) parent.mkdirs();
                    InputStream in = zip.getInputStream(e);
                    OutputStream os = new FileOutputStream(out);
                    byte[] buf = new byte[64 * 1024];
                    int n;
                    while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                    in.close();
                    os.close();
                    count++;
                }
            } catch (Exception e) {
                if (listener != null) listener.onLog("原生库解压失败 " + jar.getName() + "：" + e.getMessage());
            } finally {
                if (zip != null) {
                    try {
                        zip.close();
                    } catch (IOException ignored) {
                    }
                }
            }
        }
        if (listener != null && count > 0) listener.onLog("已解压原生库 " + count + " 个文件 → " + nativesDir);
        return count;
    }
}
