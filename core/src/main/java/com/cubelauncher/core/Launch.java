package com.cubelauncher.core;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 启动参数构建与进程启动。 */
public final class Launch {

    public static final String BRAND = "CubeLauncher";
    public static final String VERSION = "1.2.0";

    public static final class Plan {
        public final List<String> command;
        public final File gameDir;
        public final File nativesDir;
        public final String javaPath;
        public final int requiredJavaMajor;

        Plan(List<String> command, File gameDir, File nativesDir, String javaPath, int requiredJavaMajor) {
            this.command = command;
            this.gameDir = gameDir;
            this.nativesDir = nativesDir;
            this.javaPath = javaPath;
            this.requiredJavaMajor = requiredJavaMajor;
        }

        public String preview() {
            StringBuilder sb = new StringBuilder();
            for (String c : command) {
                if (sb.length() > 0) sb.append(' ');
                if (c.indexOf(' ') >= 0) sb.append('"').append(c).append('"');
                else sb.append(c);
            }
            return sb.toString();
        }

        /** 仅用于展示/复制，不含敏感令牌（离线令牌固定为 0）。 */
        public String prettyCommand() {
            return preview();
        }
    }

    private Launch() {
    }

    public static Plan build(VersionMeta meta, GamePaths paths, Auth.Session session, JavaRuntime.Jvm java,
                             int maxMemoryMb, int width, int height) throws IOException {
        return build(meta, paths, session, java, maxMemoryMb, width, height, null);
    }

    /** rulesOverride 为 null 时按桌面平台判定（Windows/Linux/macOS）。 */
    public static Plan build(VersionMeta meta, GamePaths paths, Auth.Session session, JavaRuntime.Jvm java,
                             int maxMemoryMb, int width, int height, Rules rulesOverride) throws IOException {
        int required = (int) Math.max(8, meta.javaMajor);
        if (java == null) {
            throw new IOException("未找到可用的 Java 运行时（该版本需要 Java " + required + " 或更高）");
        }
        if (java.major < required) {
            throw new IOException("Java 版本过低：当前 Java " + java.major + "，该版本需要 Java " + required);
        }

        boolean customResolution = width > 0 && height > 0;
        Map<String, Boolean> features = new HashMap<String, Boolean>();
        features.put("is_demo_user", false);
        features.put("has_custom_resolution", customResolution);
        features.put("has_quick_plays_support", false);
        features.put("is_quick_play_singleplayer", false);
        features.put("is_quick_play_multiplayer", false);
        features.put("is_quick_play_realms", false);
        Rules rules = rulesOverride != null ? rulesOverride : Rules.desktop(features);

        File nativesDir = paths.nativesDir(meta.id);
        if (!nativesDir.isDirectory()) nativesDir.mkdirs();

        // 类路径：所有允许的库 + 客户端 jar
        List<String> cp = new ArrayList<String>();
        for (Library lib : meta.libraries) {
            if (!lib.allowed(rules)) continue;
            Library.Artifact a = lib.artifact();
            if (a == null || a.path == null) continue;
            File jar = new File(paths.librariesDir(), a.path);
            if (jar.isFile() && !cp.contains(jar.getAbsolutePath())) cp.add(jar.getAbsolutePath());
        }
        File clientJar = meta.clientJar(paths);
        if (clientJar.isFile() && !cp.contains(clientJar.getAbsolutePath())) cp.add(clientJar.getAbsolutePath());
        if (cp.isEmpty()) throw new IOException("类路径为空：请先完成安装（缺少库与客户端 jar）");

        StringBuilder cpString = new StringBuilder();
        for (String s : cp) {
            if (cpString.length() > 0) cpString.append(File.pathSeparatorChar);
            cpString.append(s);
        }

        Map<String, String> subst = new LinkedHashMap<String, String>();
        subst.put("auth_player_name", session.username);
        subst.put("version_name", meta.id);
        subst.put("game_directory", paths.root.getAbsolutePath());
        subst.put("assets_root", paths.assetsDir().getAbsolutePath());
        subst.put("game_assets", new File(paths.assetVirtualDir(), meta.assetIndexId == null ? "" : meta.assetIndexId).getAbsolutePath());
        subst.put("assets_index_name", meta.assetIndexId == null ? "legacy" : meta.assetIndexId);
        subst.put("auth_uuid", session.uuid);
        subst.put("auth_access_token", session.accessToken);
        subst.put("auth_session", session.accessToken);
        subst.put("clientid", "");
        subst.put("auth_xuid", session.xuid);
        subst.put("user_type", session.userType);
        subst.put("version_type", meta.type == null ? "release" : meta.type);
        subst.put("natives_directory", nativesDir.getAbsolutePath());
        subst.put("launcher_name", BRAND);
        subst.put("launcher_version", VERSION);
        subst.put("classpath", cpString.toString());
        subst.put("classpath_separator", String.valueOf(File.pathSeparatorChar));
        subst.put("library_directory", paths.librariesDir().getAbsolutePath());
        // WE Loader 的版本清单沿用 HMCL 约定：${libraries_directory} / ${pure_directory}
        subst.put("libraries_directory", paths.librariesDir().getAbsolutePath());
        subst.put("pure_directory", paths.root.getAbsolutePath());
        subst.put("resolution_width", String.valueOf(width));
        subst.put("resolution_height", String.valueOf(height));
        subst.put("user_properties", "{}");

        List<String> jvm = resolveArgs(meta.jvmArgs, rules, subst);
        if (jvm.isEmpty()) {
            jvm.add("-Djava.library.path=" + nativesDir.getAbsolutePath());
            jvm.add("-cp");
            jvm.add(cpString.toString());
        } else if (!containsFlag(jvm, "-cp") && !containsFlag(jvm, "-classpath")) {
            jvm.add("-cp");
            jvm.add(cpString.toString());
        }

        List<String> cmd = new ArrayList<String>();
        cmd.add(java.javaExecutable.getAbsolutePath());
        if (maxMemoryMb > 0) {
            cmd.add("-Xmx" + maxMemoryMb + "M");
            cmd.add("-Xms" + Math.max(256, maxMemoryMb / 4) + "M");
        }
        cmd.add("-Dfile.encoding=UTF-8");
        cmd.add("-Dminecraft.launcher.brand=" + BRAND);
        cmd.add("-Dminecraft.launcher.version=" + VERSION);
        cmd.add("-Dlog4j2.formatMsgNoLookups=true");
        if (meta.logArgument != null && meta.logFileId != null) {
            File logConfig = new File(paths.logConfigsDir(), meta.logFileId);
            if (logConfig.isFile()) {
                cmd.add(meta.logArgument.replace("${path}", logConfig.getAbsolutePath()));
            }
        }
        cmd.addAll(jvm);

        String mainClass = meta.mainClass;
        if (mainClass == null || mainClass.isEmpty()) mainClass = "net.minecraft.client.main.Main";
        cmd.add(mainClass);

        List<String> game = resolveArgs(meta.gameArgs, rules, subst);
        if (game.isEmpty() && meta.minecraftArguments != null && !meta.minecraftArguments.isEmpty()) {
            for (String tok : tokenize(meta.minecraftArguments)) game.add(substitute(tok, subst));
        }
        if (game.isEmpty()) {
            // 极老版本兜底参数
            game.add("--username");
            game.add(session.username);
            game.add("--session");
            game.add(session.accessToken);
            game.add("--version");
            game.add(meta.id);
            game.add("--gameDir");
            game.add(paths.root.getAbsolutePath());
            game.add("--assetsDir");
            game.add(paths.assetsDir().getAbsolutePath());
        }
        cmd.addAll(game);

        return new Plan(cmd, paths.root, nativesDir, java.javaExecutable.getAbsolutePath(), required);
    }

    public static Process start(Plan plan) throws IOException {
        ProcessBuilder pb = new ProcessBuilder(plan.command);
        pb.directory(plan.gameDir);
        pb.redirectErrorStream(true);
        File logs = new File(plan.gameDir, "logs");
        logs.mkdirs();
        File logFile = new File(logs, "launcher-" + System.currentTimeMillis() + ".log");
        pb.redirectOutput(ProcessBuilder.Redirect.appendTo(logFile));
        return pb.start();
    }

    public static Process startStreaming(Plan plan, OutputStream out) throws IOException {
        ProcessBuilder pb = new ProcessBuilder(plan.command);
        pb.directory(plan.gameDir);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        final java.io.InputStream in = p.getInputStream();
        final OutputStream sink = out;
        Thread t = new Thread(new Runnable() {
            public void run() {
                byte[] buf = new byte[8192];
                int n;
                try {
                    while ((n = in.read(buf)) > 0) {
                        if (sink != null) {
                            sink.write(buf, 0, n);
                            sink.flush();
                        }
                    }
                } catch (IOException ignored) {
                }
            }
        }, "mc-output");
        t.setDaemon(true);
        t.start();
        return p;
    }

    // ------------------------------------------------------------------

    static List<String> resolveArgs(List<Object> raw, Rules rules, Map<String, String> subst) {
        List<String> out = new ArrayList<String>();
        if (raw == null) return out;
        for (Object o : raw) {
            if (o instanceof String) {
                out.add(substitute((String) o, subst));
            } else if (o instanceof Map) {
                Map<String, Object> m = Json.obj(o);
                if (!rules.allows(Json.arr(m.get("rules")))) continue;
                Object v = m.get("value");
                if (v instanceof String) {
                    out.add(substitute((String) v, subst));
                } else if (v instanceof List) {
                    for (Object item : Json.arr(v)) out.add(substitute(String.valueOf(item), subst));
                }
            }
        }
        return out;
    }

    static String substitute(String s, Map<String, String> subst) {
        if (s == null) return "";
        String r = s;
        for (Map.Entry<String, String> e : subst.entrySet()) {
            r = r.replace("${" + e.getKey() + "}", e.getValue() == null ? "" : e.getValue());
        }
        return r;
    }

    private static boolean containsFlag(List<String> args, String flag) {
        for (String a : args) {
            if (a.equals(flag) || a.startsWith(flag + "=")) return true;
        }
        return false;
    }

    /** 旧版 minecraftArguments 按空白切分，支持双引号包裹含空格的值。 */
    static List<String> tokenize(String s) {
        List<String> out = new ArrayList<String>();
        StringBuilder cur = new StringBuilder();
        boolean quote = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') {
                quote = !quote;
            } else if (!quote && Character.isWhitespace(c)) {
                if (cur.length() > 0) {
                    out.add(cur.toString());
                    cur.setLength(0);
                }
            } else {
                cur.append(c);
            }
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }
}
