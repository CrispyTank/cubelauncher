package com.cubelauncher.core;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** version JSON 里的 rules（操作系统 / 特性）判定。 */
public final class Rules {

    public final String osName;
    public final String osArch;
    public final String osVersion;
    public final Map<String, Boolean> features;

    public Rules(String osName, String osArch, String osVersion, Map<String, Boolean> features) {
        this.osName = osName;
        this.osArch = osArch;
        this.osVersion = osVersion;
        this.features = features;
    }

    public static String detectOsName() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) return "windows";
        if (os.contains("mac") || os.contains("darwin")) return "osx";
        return "linux";
    }

    public static String detectOsArch() {
        String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        if (arch.contains("64")) return "x86_64";
        return "x86";
    }

    public static Rules desktop(Map<String, Boolean> features) {
        return new Rules(detectOsName(), detectOsArch(), System.getProperty("os.version", ""), features);
    }

    public static Rules forAndroid(Map<String, Boolean> features) {
        return new Rules("android", "aarch64", "", features);
    }

    public boolean allows(List<Object> rules) {
        if (rules == null || rules.isEmpty()) return true;
        boolean allowed = false;
        for (Object o : rules) {
            Map<String, Object> rule = Json.obj(o);
            String action = Json.str(rule, "action", "allow");
            if (matches(rule)) {
                allowed = "allow".equals(action);
            }
        }
        return allowed;
    }

    private boolean matches(Map<String, Object> rule) {
        Map<String, Object> os = Json.obj(rule.get("os"));
        if (!os.isEmpty()) {
            String name = Json.str(os, "name");
            if (name != null && !name.isEmpty() && !name.equalsIgnoreCase(osName)) return false;
            String arch = Json.str(os, "arch");
            if (arch != null && !arch.isEmpty() && !arch.equalsIgnoreCase(osArch)) return false;
            String version = Json.str(os, "version");
            if (version != null && !version.isEmpty()) {
                try {
                    if (!Pattern.compile(version).matcher(osVersion == null ? "" : osVersion).find()) return false;
                } catch (Exception ignored) {
                }
            }
        }
        Map<String, Object> feat = Json.obj(rule.get("features"));
        if (!feat.isEmpty()) {
            for (Map.Entry<String, Object> e : feat.entrySet()) {
                boolean want = e.getValue() instanceof Boolean ? (Boolean) e.getValue() : Boolean.parseBoolean(String.valueOf(e.getValue()));
                boolean has = features != null && Boolean.TRUE.equals(features.get(e.getKey()));
                if (want != has) return false;
            }
        }
        return true;
    }
}
