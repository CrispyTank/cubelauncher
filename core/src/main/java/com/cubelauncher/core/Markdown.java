package com.cubelauncher.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 极简 Markdown → HTML（供 Swing JEditorPane / Android Html.fromHtml 使用）。
 * 只覆盖 Modrinth 简介里常见的语法：标题、列表、引用、代码、表格、链接、粗体斜体、分割线。
 */
public final class Markdown {

    private Markdown() {
    }

    public static String toHtml(String md, boolean dark) {
        String text = md == null ? "" : md.replace("\r\n", "\n");
        text = stripHtml(text);
        String color = dark ? "#E9EAEC" : "#202124";
        String muted = dark ? "#9AA0A6" : "#5F6368";
        String codeBg = dark ? "#26282C" : "#F1F3F4";
        String accent = "#E8762A";
        StringBuilder sb = new StringBuilder();
        sb.append("<html><body style=\"font-family:'Microsoft YaHei','PingFang SC',sans-serif;font-size:11px;color:")
                .append(color).append(";\">");
        sb.append("<div style=\"margin:0;padding:2px 4px;\">");
        String[] lines = text.split("\n", -1);
        boolean inFence = false;
        boolean inUl = false;
        boolean inOl = false;
        boolean inQuote = false;
        StringBuilder para = new StringBuilder();
        StringBuilder fence = new StringBuilder();
        List<String> table = new ArrayList<String>();
        for (String raw : lines) {
            String line = raw;
            String trim = line.trim();
            if (inFence) {
                if (trim.startsWith("```") || trim.startsWith("~~~")) {
                    inFence = false;
                    sb.append("<pre style=\"background:").append(codeBg).append(";padding:6px;font-family:monospace;font-size:10px;\">")
                            .append(escape(fence.toString())).append("</pre>");
                    fence.setLength(0);
                } else {
                    fence.append(line).append('\n');
                }
                continue;
            }
            if (trim.startsWith("```") || trim.startsWith("~~~")) {
                flushPara(sb, para);
                closeLists(sb, inUl, inOl);
                inUl = false;
                inOl = false;
                inFence = true;
                continue;
            }
            if (trim.startsWith("|")) {
                flushPara(sb, para);
                table.add(trim);
                continue;
            } else if (!table.isEmpty()) {
                flushTable(sb, table, dark, color, muted, codeBg);
            }
            if (trim.isEmpty()) {
                flushPara(sb, para);
                closeLists(sb, inUl, inOl);
                inUl = false;
                inOl = false;
                if (inQuote) {
                    sb.append("</div>");
                    inQuote = false;
                }
                continue;
            }
            if (trim.matches("^([-*_])\\1{2,}$")) {
                flushPara(sb, para);
                closeLists(sb, inUl, inOl);
                inUl = false;
                inOl = false;
                sb.append("<hr style=\"color:").append(muted).append(";\"/>");
                continue;
            }
            if (trim.startsWith("#")) {
                flushPara(sb, para);
                closeLists(sb, inUl, inOl);
                inUl = false;
                inOl = false;
                int level = 0;
                while (level < trim.length() && trim.charAt(level) == '#') level++;
                String title = trim.substring(Math.min(level + 1, trim.length())).trim();
                int size = Math.max(12, 20 - level * 2);
                sb.append("<div style=\"font-size:").append(size).append("px;font-weight:bold;margin:10px 0 4px 0;color:")
                        .append(color).append(";\">").append(inline(title, accent)).append("</div>");
                continue;
            }
            if (trim.startsWith(">")) {
                flushPara(sb, para);
                closeLists(sb, inUl, inOl);
                inUl = false;
                inOl = false;
                if (!inQuote) {
                    sb.append("<div style=\"margin:4px 0 6px 6px;padding:2px 8px;border-left:3px solid ")
                            .append(accent).append(";color:").append(muted).append(";\">");
                    inQuote = true;
                }
                sb.append(inline(trim.substring(1).trim(), accent)).append("<br/>");
                continue;
            }
            if (trim.matches("^[-*+]\\s+.*")) {
                flushPara(sb, para);
                if (inOl) {
                    sb.append("</ol>");
                    inOl = false;
                }
                if (!inUl) {
                    sb.append("<ul style=\"margin:3px 0 3px 16px;\">");
                    inUl = true;
                }
                sb.append("<li style=\"margin:1px 0;\">").append(inline(trim.substring(2), accent)).append("</li>");
                continue;
            }
            if (trim.matches("^\\d+[.)]\\s+.*")) {
                flushPara(sb, para);
                if (inUl) {
                    sb.append("</ul>");
                    inUl = false;
                }
                if (!inOl) {
                    sb.append("<ol style=\"margin:3px 0 3px 16px;\">");
                    inOl = true;
                }
                int sp = trim.indexOf(' ');
                sb.append("<li style=\"margin:1px 0;\">").append(inline(trim.substring(sp + 1), accent)).append("</li>");
                continue;
            }
            if (inUl || inOl) {
                closeLists(sb, inUl, inOl);
                inUl = false;
                inOl = false;
            }
            if (para.length() > 0) para.append(' ');
            para.append(trim);
        }
        if (inFence && fence.length() > 0) {
            sb.append("<pre style=\"background:").append(codeBg).append(";padding:6px;font-family:monospace;font-size:10px;\">")
                    .append(escape(fence.toString())).append("</pre>");
        }
        flushPara(sb, para);
        closeLists(sb, inUl, inOl);
        if (inQuote) sb.append("</div>");
        if (!table.isEmpty()) flushTable(sb, table, dark, color, muted, codeBg);
        sb.append("<br/></div></body></html>");
        return sb.toString();
    }

    private static void flushPara(StringBuilder sb, StringBuilder para) {
        if (para.length() == 0) return;
        sb.append("<p style=\"margin:2px 0 6px 0;line-height:150%;\">").append(inline(para.toString(), "#E8762A"))
                .append("</p>");
        para.setLength(0);
    }

    private static void closeLists(StringBuilder sb, boolean ul, boolean ol) {
        if (ul) sb.append("</ul>");
        if (ol) sb.append("</ol>");
    }

    private static void flushTable(StringBuilder sb, List<String> rows, boolean dark, String color, String muted,
                                   String codeBg) {
        if (rows.isEmpty()) return;
        sb.append("<table border=\"1\" cellspacing=\"0\" cellpadding=\"3\" style=\"border-color:").append(muted)
                .append(";font-size:10px;margin:4px 0;\">");
        boolean header = true;
        for (String row : rows) {
            if (row.matches("\\|?[\\s:|-]+\\|?")) continue;
            String[] cells = row.split("\\|", -1);
            sb.append("<tr>");
            for (int i = 1; i < cells.length - 1; i++) {
                String cell = cells[i].trim();
                if (header) {
                    sb.append("<th style=\"background:").append(codeBg).append(";color:").append(color)
                            .append(";text-align:left;\">").append(inline(cell, "#E8762A")).append("</th>");
                } else {
                    sb.append("<td>").append(inline(cell, "#E8762A")).append("</td>");
                }
            }
            sb.append("</tr>");
            header = false;
        }
        sb.append("</table>");
        rows.clear();
    }

    /** 行内元素：转义 + 粗体/斜体/行内代码/链接。 */
    public static String inline(String s, String accent) {
        String t = escape(s);
        t = t.replaceAll("`([^`]{1,200})`", "<code style=\"background:#26282C;padding:1px 3px;font-family:monospace;font-size:10px;\">$1</code>");
        t = t.replaceAll("\\*\\*([^*]{1,300})\\*\\*", "<b>$1</b>");
        t = t.replaceAll("__([^_]{1,300})__", "<b>$1</b>");
        t = t.replaceAll("(?<![*\\w])\\*([^*\\n]{1,300})\\*(?![*\\w])", "<i>$1</i>");
        t = t.replaceAll("!\\[([^\\]]{0,80})\\]\\(([^)\\s]{1,500})\\)",
                "<i>$1</i>");
        t = t.replaceAll("\\[([^\\]]{1,120})\\]\\(([^)\\s]{1,500})\\)",
                "<a href=\"$2\" style=\"color:" + accent + ";\">$1</a>");
        t = t.replaceAll("<a href=\"(https?://[^\"]{1,500})\"", "<a href=\"$1\"");
        return t;
    }

    private static String escape(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&': sb.append("&amp;"); break;
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '"': sb.append("&quot;"); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }

    /** 去掉原始 HTML 标签（Modrinth 简介里常见 <center>、<img> 等），避免在富文本里露出源码。 */
    private static String stripHtml(String md) {
        String t = md.replaceAll("<(script|style)[^>]*>[\\s\\S]*?</\\1>", "");
        t = t.replaceAll("<!--[\\s\\S]*?-->", "");
        t = t.replaceAll("</?[a-zA-Z][^>]{0,300}>", "");
        t = t.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">");
        return t;
    }

    /** 纯文本摘要（列表行用），去掉 Markdown 标记。 */
    public static String plain(String md, int maxLen) {
        if (md == null) return "";
        String t = stripHtml(md);
        t = t.replaceAll("```[\\s\\S]*?```", " ");
        t = t.replaceAll("[#>*_`\\[\\]()!-]", " ");
        t = t.replaceAll("\\s+", " ").trim();
        if (maxLen > 0 && t.length() > maxLen) t = t.substring(0, maxLen) + "…";
        return t;
    }
}
