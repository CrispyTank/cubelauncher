package com.cubelauncher.tools;

import com.cubelauncher.core.Auth;
import com.cubelauncher.core.DownloadTask;
import com.cubelauncher.core.GamePaths;
import com.cubelauncher.core.Installer;
import com.cubelauncher.core.JavaRuntime;
import com.cubelauncher.core.Json;
import com.cubelauncher.core.Launch;
import com.cubelauncher.core.LauncherApi;
import com.cubelauncher.core.Manifest;
import com.cubelauncher.core.Mirror;
import com.cubelauncher.core.Modrinth;
import com.cubelauncher.core.ProgressListener;
import com.cubelauncher.core.Settings;
import com.cubelauncher.core.VersionMeta;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;

/** 无界面自测/命令行工具：用于在服务器上验证清单、镜像、下载、安装与启动参数。 */
public final class Cli {

    private static boolean quiet = false;

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            usage();
            return;
        }
        String cmd = args[0];
        File settingsFile = new File(System.getProperty("user.home"), ".cubelauncher/settings.json");
        String gameDir = System.getProperty("cubelauncher.home");
        LauncherApi api = new LauncherApi(settingsFile);
        if (gameDir != null && !gameDir.isEmpty()) api.settings.gameDir = gameDir;
        if (api.settings.gameDir == null) api.settings.gameDir = Settings.defaultGameDir();

        ProgressListener listener = new ConsoleListener();

        if ("mirrors".equals(cmd)) {
            testMirrors();
        } else if ("list".equals(cmd)) {
            String kw = args.length > 1 ? args[1] : "";
            Manifest m = api.manifest(true, listener);
            System.out.println("清单来源：" + m.sourceUrl + (m.fromCache ? "（本地缓存）" : ""));
            System.out.println("共 " + m.versions.size() + " 个版本；最新正式版 " + m.latestRelease
                    + "，最新快照 " + m.latestSnapshot);
            List<Manifest.Entry> list = m.filter(kw, "all");
            int n = Math.min(15, list.size());
            for (int i = 0; i < n; i++) {
                Manifest.Entry e = list.get(i);
                System.out.println("  " + e.id + " | " + e.typeLabel() + " | " + e.releaseTime + " | " + e.url);
            }
            if ("--csv".equals(lastArg(args))) {
                File out = new File(api.paths().metaCacheDir(), "versions.csv");
                write(out, m.toCsv());
                System.out.println("已导出 CSV：" + out.getAbsolutePath());
            }
        } else if ("install".equals(cmd)) {
            String id = args[1];
            Installer.Result r = api.install(id, listener);
            System.out.println("安装结果：" + (r.ok ? "成功" : "失败 " + r.failures));
        } else if ("plan".equals(cmd)) {
            String id = args[1];
            Launch.Plan p = api.plan(id, 854, 480, listener);
            System.out.println(p.prettyCommand());
        } else if ("launch".equals(cmd)) {
            String id = args[1];
            int seconds = args.length > 2 ? Integer.parseInt(args[2]) : 25;
            Launch.Plan p = api.plan(id, 854, 480, listener);
            System.out.println("命令：" + p.preview());
            Process proc = Launch.startStreaming(p, System.out);
            long deadline = System.currentTimeMillis() + seconds * 1000L;
            while (System.currentTimeMillis() < deadline && proc.isAlive()) {
                Thread.sleep(500);
            }
            if (proc.isAlive()) {
                System.out.println("进程仍在运行（判断为启动成功），3 秒后结束");
                Thread.sleep(3000);
                proc.destroy();
            } else {
                System.out.println("进程已退出，退出码 " + proc.exitValue());
            }
        } else if ("meta".equals(cmd)) {
            String id = args[1];
            Manifest m = api.manifest(true, listener);
            VersionMeta meta = api.installer(listener).resolve(m, id);
            System.out.println("版本 " + meta.id + " / 类型 " + meta.type + " / 主类 " + meta.mainClass);
            System.out.println("Java 需求：" + meta.javaMajor + "，资源索引：" + meta.assetIndexId);
            System.out.println("库数量：" + meta.libraries.size() + "，game 参数 " + meta.gameArgs.size()
                    + "，jvm 参数 " + meta.jvmArgs.size());
            System.out.println("客户端 jar：" + meta.clientJar(api.paths()));
        } else if ("we".equals(cmd)) {
            if (args.length > 1 && "list".equals(args[1])) {
                String id = api.weLoaderId();
                if (id == null) {
                    System.out.println("未安装 WE Loader（命令 `we` 可一键安装 " + com.cubelauncher.core.WeLoader.VERSION + "）");
                } else {
                    System.out.println("已安装：" + id + "，目录 " + api.paths().versionDir(id));
                    System.out.println("示例模组：" + com.cubelauncher.core.WeLoader.exampleMods(api.paths(), id));
                }
            } else {
                String id = api.installWeLoader(listener);
                System.out.println("已安装 WE Loader 派生版本：" + id);
                System.out.println("启动方式：launch " + id + "  （注入参数 -javaagent:...we-loader-*.jar=.../mods）");
            }
        } else if ("fabric".equals(cmd)) {
            String gv = args[1];
            if (args.length > 2) {
                String id = api.installFabric(gv, args[2], listener);
                System.out.println("已安装 Fabric 派生版本：" + id);
            } else {
                java.util.List<com.cubelauncher.core.FabricInstaller.Loader> ls = api.fabricLoaders(gv);
                System.out.println("Fabric 适配 " + gv + " 的加载器共 " + ls.size() + " 个，最新：");
                for (int i = 0; i < Math.min(6, ls.size()); i++) System.out.println("  " + ls.get(i));
            }
        } else if ("java".equals(cmd)) {
            for (JavaRuntime.Jvm j : api.javaList()) System.out.println(j.label());
        } else if ("mods".equals(cmd)) {
            String query = args.length > 1 ? args[1] : "sodium";
            String gv = args.length > 2 ? args[2] : "1.20.1";
            String loader = args.length > 3 ? args[3] : "fabric";
            List<Modrinth.Hit> hits = api.searchMods(query, gv, loader);
            System.out.println("Modrinth 命中 " + hits.size() + " 个");
            for (Modrinth.Hit h : hits) {
                System.out.println("  " + h.title + "（" + h.slug + "）下载 " + h.downloads + "：" + h.description);
            }
        } else if ("project".equals(cmd)) {
            String slug = args.length > 1 ? args[1] : "sodium";
            Modrinth.Project p = api.modProject(slug);
            System.out.println("项目：" + p.title + "（" + p.slug + "）");
            System.out.println("下载 " + p.downloads + " · 关注 " + p.followers + " · 许可 " + p.licenseName);
            System.out.println("分类：" + Modrinth.join(p.categories, " / "));
            System.out.println("图标：" + p.iconUrl);
            System.out.println("图片：" + p.gallery.size() + " 张");
            for (String g : p.gallery) System.out.println("  " + g);
            System.out.println("网页：" + p.webUrl());
            System.out.println("简介：" + p.description);
        } else if ("modversions".equals(cmd)) {
            String slug = args.length > 1 ? args[1] : "sodium";
            String gv = args.length > 2 ? args[2] : "";
            List<Modrinth.VersionInfo> vs = gv.isEmpty()
                    ? api.modVersions(slug) : Modrinth.versions(slug, gv, null);
            System.out.println(slug + " 共 " + vs.size() + " 个版本" + (gv.isEmpty() ? "" : "（游戏版本 " + gv + "）"));
            for (int i = 0; i < Math.min(15, vs.size()); i++) {
                Modrinth.VersionInfo v = vs.get(i);
                System.out.println("  " + v.versionNumber + " | " + v.typeLabel() + " | " + v.dateText()
                        + " | " + Modrinth.join(v.gameVersions, ",") + " | " + Modrinth.join(v.loaders, ",")
                        + " | " + v.primaryFile().filename);
            }
        } else if ("translate".equals(cmd)) {
            String markdown = args[1];
            System.out.println(api.translateToChinese(markdown));
        } else if ("installmod".equals(cmd)) {
            String slug = args[1];
            String gv = args[2];
            String loader = args[3];
            File f = api.installMod(slug, gv, loader, listener);
            System.out.println("已安装模组：" + f.getAbsolutePath());
        } else {
            usage();
        }
    }

    private static String lastArg(String[] args) {
        return args[args.length - 1];
    }

    private static void testMirrors() throws Exception {
        for (Mirror m : Mirror.BUILTIN) {
            long start = System.currentTimeMillis();
            try {
                Manifest mm = Manifest.fetch(m, new File(System.getProperty("java.io.tmpdir"), "cl-mirror-test"), null);
                System.out.println(String.format("%-12s %-24s OK  %d 个版本  %dms",
                        m.id, m.name, mm.versions.size(), System.currentTimeMillis() - start));
            } catch (Exception e) {
                System.out.println(String.format("%-12s %-24s FAIL %s", m.id, m.name, e.getMessage()));
            }
        }
    }

    private static void write(File f, String text) throws Exception {
        File parent = f.getParentFile();
        if (parent != null) parent.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        out.write(text.getBytes("UTF-8"));
        out.close();
    }

    private static void usage() {
        System.out.println("用法：cli <mirrors|list|meta|install|plan|launch|we|fabric|java|mods|project|modversions|translate|installmod> ...");
    }

    /** 控制台进度：文件级进度打点 + 整体百分比，不刷屏。 */
    static final class ConsoleListener implements ProgressListener {
        private int lastPercent = -1;
        private long lastPrint;

        public void onLog(String line) {
            if (!quiet) System.out.println("[日志] " + line);
        }

        public void onTaskProgress(String label, long done, long total) {
            if (total <= 0) return;
            int pct = (int) (done * 100 / total);
            long now = System.currentTimeMillis();
            if (pct != lastPercent && now - lastPrint > 800) {
                lastPercent = pct;
                lastPrint = now;
                System.out.print("\r  " + label + " " + pct + "%   ");
            }
        }

        public void onOverall(long doneBytes, long totalBytes, int doneFiles, int totalFiles) {
            if (totalFiles <= 0) return;
            int pct = (int) (doneFiles * 100L / totalFiles);
            if (doneFiles == totalFiles || doneFiles % 50 == 0) {
                System.out.println("\r  总进度 " + doneFiles + "/" + totalFiles + " 文件（" + pct + "%），已下载 "
                        + DownloadTask.Human.bytes(doneBytes));
            }
        }

        public void onFileFailed(String label, String reason) {
            System.out.println("\r  [失败] " + label + "：" + reason);
        }
    }
}
