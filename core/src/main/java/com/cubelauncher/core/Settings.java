package com.cubelauncher.core;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/** 启动器设置，存放在应用私有目录（桌面：~/.cubelauncher/settings.json；手机：App 私有目录）。 */
public final class Settings {

    public String gameDir;
    public String mirrorId = "bmclapi";
    public String customMirrorUrl = "";
    public boolean allowOfficialFallback = true;
    public int threads = 8;
    public int maxMemoryMb = 2048;
    public String username = "Steve";
    public String javaPath = "";
    public String selectedVersion = "";
    public int windowWidth = 854;
    public int windowHeight = 480;
    public String curseForgeApiKey = "";
    public String translatorKey = "";
    public String translatorRegion = "";
    public boolean closeAfterLaunch = false;

    public static Settings defaults(File settingsFile) {
        Settings s = new Settings();
        s.gameDir = defaultGameDir();
        return s;
    }

    public static String defaultGameDir() {
        String home = System.getProperty("user.home", ".");
        return new File(home, ".minecraft").getAbsolutePath();
    }

    public static Settings load(File file) {
        Settings s = new Settings();
        s.gameDir = defaultGameDir();
        if (file == null || !file.isFile()) return s;
        try {
            Map<String, Object> m = Json.parseObject(VersionMeta.readText(file));
            s.gameDir = Json.str(m, "gameDir", s.gameDir);
            s.mirrorId = Json.str(m, "mirrorId", s.mirrorId);
            s.customMirrorUrl = Json.str(m, "customMirrorUrl", "");
            s.allowOfficialFallback = Json.bool(m, "allowOfficialFallback", true);
            s.threads = (int) Json.num(m, "threads", 8);
            s.maxMemoryMb = (int) Json.num(m, "maxMemoryMb", 2048);
            s.username = Json.str(m, "username", "Steve");
            s.javaPath = Json.str(m, "javaPath", "");
            s.selectedVersion = Json.str(m, "selectedVersion", "");
            s.windowWidth = (int) Json.num(m, "windowWidth", 854);
            s.windowHeight = (int) Json.num(m, "windowHeight", 480);
            s.curseForgeApiKey = Json.str(m, "curseForgeApiKey", "");
            s.translatorKey = Json.str(m, "translatorKey", "");
            s.translatorRegion = Json.str(m, "translatorRegion", "");
            s.closeAfterLaunch = Json.bool(m, "closeAfterLaunch", false);
        } catch (Exception ignored) {
        }
        return s;
    }

    public void save(File file) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("gameDir", gameDir);
        m.put("mirrorId", mirrorId);
        m.put("customMirrorUrl", customMirrorUrl);
        m.put("allowOfficialFallback", allowOfficialFallback);
        m.put("threads", threads);
        m.put("maxMemoryMb", maxMemoryMb);
        m.put("username", username);
        m.put("javaPath", javaPath);
        m.put("selectedVersion", selectedVersion);
        m.put("windowWidth", windowWidth);
        m.put("windowHeight", windowHeight);
        m.put("curseForgeApiKey", curseForgeApiKey);
        m.put("translatorKey", translatorKey);
        m.put("translatorRegion", translatorRegion);
        m.put("closeAfterLaunch", closeAfterLaunch);
        try {
            File parent = file.getParentFile();
            if (parent != null) parent.mkdirs();
            FileOutputStream out = new FileOutputStream(file);
            out.write(Json.stringify(m).getBytes("UTF-8"));
            out.close();
        } catch (IOException ignored) {
        }
    }

    public Mirror resolveMirror() {
        if (customMirrorUrl != null && !customMirrorUrl.trim().isEmpty()) {
            return new Mirror("custom", "自定义源", customMirrorUrl.trim(), false);
        }
        return Mirror.byId(mirrorId);
    }

    public GamePaths paths() {
        return new GamePaths(new File(gameDir));
    }
}
