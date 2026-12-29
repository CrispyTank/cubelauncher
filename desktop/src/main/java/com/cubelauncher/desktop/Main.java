package com.cubelauncher.desktop;

import com.cubelauncher.core.LauncherApi;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.io.File;

/** 桌面端入口。 */
public final class Main {

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        Theme.apply();

        File settingsFile = new File(System.getProperty("user.home"), ".cubelauncher/settings.json");
        LauncherApi api = new LauncherApi(settingsFile);
        String openMod = null;
        for (int i = 0; i < args.length; i++) {
            if ("--game-dir".equals(args[i]) && i + 1 < args.length) {
                api.settings.gameDir = args[i + 1];
                api.saveSettings();
            } else if ("--mod-detail".equals(args[i]) && i + 1 < args.length) {
                openMod = args[i + 1];  // 调试用：直接打开某模组详情，例如 sodium
            }
        }
        if (api.settings.gameDir == null || api.settings.gameDir.trim().isEmpty()) {
            api.settings.gameDir = com.cubelauncher.core.Settings.defaultGameDir();
        }
        final String slug = openMod;
        final LauncherApi fapi = api;
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                MainFrame frame = new MainFrame(fapi);
                frame.setVisible(true);
                if (slug != null) {
                    frame.openModDetailForTest(slug);
                }
            }
        });
    }
}
