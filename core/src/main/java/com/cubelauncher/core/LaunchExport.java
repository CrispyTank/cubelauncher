package com.cubelauncher.core;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 启动参数导出：把已构建好的命令写成 .sh / .bat / .json，
 * 便于手机端交给 PojavLauncher、FCL 等自带 Java + LWJGL 的运行环境执行。
 */
public final class LaunchExport {

    private LaunchExport() {
    }

    public static File writeShell(Launch.Plan plan, File dir, String versionId) throws IOException {
        mkdir(dir);
        File f = new File(dir, "launch-" + versionId + ".sh");
        StringBuilder sb = new StringBuilder();
        sb.append("#!/bin/sh\n");
        sb.append("# CubeLauncher 导出的启动脚本：把 JAVA 换成你的 java 可执行文件后执行\n");
        sb.append("JAVA=\"${JAVA:-java}\"\n");
        sb.append("cd \"").append(plan.gameDir.getAbsolutePath()).append("\" || exit 1\n");
        sb.append("\"$JAVA\"");
        List<String> cmd = plan.command;
        for (int i = 1; i < cmd.size(); i++) {
            sb.append(' ').append(quote(cmd.get(i)));
        }
        sb.append('\n');
        write(f, sb.toString());
        return f;
    }

    public static File writeBatch(Launch.Plan plan, File dir, String versionId) throws IOException {
        mkdir(dir);
        File f = new File(dir, "launch-" + versionId + ".bat");
        StringBuilder sb = new StringBuilder();
        sb.append("@echo off\r\n");
        sb.append("set JAVA=java\r\n");
        sb.append("cd /d \"").append(plan.gameDir.getAbsolutePath()).append("\"\r\n");
        sb.append("\"%JAVA%\"");
        List<String> cmd = plan.command;
        for (int i = 1; i < cmd.size(); i++) {
            sb.append(' ').append(quoteWindows(cmd.get(i)));
        }
        sb.append("\r\n");
        write(f, sb.toString());
        return f;
    }

    public static File writeJson(Launch.Plan plan, File dir, String versionId) throws IOException {
        mkdir(dir);
        File f = new File(dir, "launch-" + versionId + ".json");
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("id", versionId);
        m.put("gameDir", plan.gameDir.getAbsolutePath());
        List<String> cmd = new ArrayList<String>(plan.command);
        if (!cmd.isEmpty()) cmd.set(0, "java");
        m.put("command", cmd);
        m.put("note", "command[0] 是 java 可执行文件，可替换为运行环境自带的 java；"
                + "手机端可交给 PojavLauncher / FCL 等使用自带 Java 与 LWJGL 的运行环境执行。");
        write(f, Json.stringify(m));
        return f;
    }

    private static void mkdir(File dir) throws IOException {
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
            throw new IOException("无法创建目录 " + dir);
        }
    }

    private static void write(File f, String text) throws IOException {
        FileOutputStream out = new FileOutputStream(f);
        out.write(text.getBytes("UTF-8"));
        out.close();
    }

    private static String quote(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }

    private static String quoteWindows(String s) {
        return "\"" + s.replace("\"", "\\\"") + "\"";
    }
}
