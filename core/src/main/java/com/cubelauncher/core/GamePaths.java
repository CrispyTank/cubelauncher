package com.cubelauncher.core;

import java.io.File;

/** 游戏目录布局（标准 .minecraft 结构，可直接被其他启动器复用）。 */
public final class GamePaths {

    public final File root;

    public GamePaths(File root) {
        this.root = root;
    }

    public File versionsDir() {
        return new File(root, "versions");
    }

    public File librariesDir() {
        return new File(root, "libraries");
    }

    public File assetsDir() {
        return new File(root, "assets");
    }

    public File modsDir() {
        return new File(root, "mods");
    }

    public File runtimeDir() {
        return new File(root, "runtime");
    }

    public File logsDir() {
        return new File(root, "logs");
    }

    public File metaCacheDir() {
        return new File(root, ".cubelauncher");
    }

    public File versionDir(String id) {
        return new File(versionsDir(), id);
    }

    public File versionJson(String id) {
        return new File(versionDir(id), id + ".json");
    }

    public File versionJar(String id) {
        return new File(versionDir(id), id + ".jar");
    }

    public File nativesDir(String id) {
        return new File(versionDir(id), "natives");
    }

    public File assetObjectsDir() {
        return new File(assetsDir(), "objects");
    }

    public File assetIndexesDir() {
        return new File(assetsDir(), "indexes");
    }

    public File assetVirtualDir() {
        return new File(assetsDir(), "virtual");
    }

    public File logConfigsDir() {
        return new File(assetsDir(), "log_configs");
    }

    public File assetObject(String hash) {
        String h = hash == null ? "" : hash;
        String prefix = h.length() >= 2 ? h.substring(0, 2) : "00";
        return new File(new File(assetObjectsDir(), prefix), h);
    }

    public File settingsFile() {
        return new File(root, "cubelauncher.json");
    }

    public void ensureBaseDirs() {
        mkdirs(root);
        mkdirs(versionsDir());
        mkdirs(librariesDir());
        mkdirs(assetsDir());
        mkdirs(modsDir());
        mkdirs(logsDir());
        mkdirs(metaCacheDir());
    }

    private static void mkdirs(File f) {
        if (!f.isDirectory()) {
            //noinspection ResultOfMethodCallIgnored
            f.mkdirs();
        }
    }
}
