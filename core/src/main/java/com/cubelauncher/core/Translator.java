package com.cubelauncher.core;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 微软翻译（Microsoft Translator）。
 *
 * 两种通道：
 * 1) 官方 Azure Translator v3：设置里填 Key（可选区域）即可，稳定、有免费额度（F0）。
 * 2) Edge 免费通道：无 Key 时尝试 edge.microsoft.com 的临时令牌；中国大陆网络通常不可用，
 *    失败时给出明确提示，引导用户填 Key。
 *
 * 译文按「原文 + 目标语言」做本地磁盘缓存，重复打开详情页不再请求网络。
 */
public final class Translator {

    public static final String TARGET = "zh-Hans";
    private static final String AZURE = "https://api.cognitive.microsofttranslator.com";
    private static final String EDGE_AUTH = "https://edge.microsoft.com/translate/auth";
    private static final String EDGE_API = "https://api-edge.cognitive.microsofttranslator.com";
    private static final int MAX_ITEMS = 40;
    private static final int MAX_CHARS = 3500;

    private static String edgeToken;
    private static long edgeTokenAt;

    private Translator() {
    }

    public static boolean hasKey(String key) {
        return key != null && !key.trim().isEmpty();
    }

    /** 判断一段文本是否值得翻译（含拉丁字母才算）。 */
    public static boolean translatable(String s) {
        if (s == null) return false;
        int letters = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) letters++;
        }
        return letters >= 3;
    }

    /** 翻译单段文本。key 为空时走 Edge 免费通道。 */
    public static String translate(String text, String key, String region) throws IOException {
        if (text == null || text.trim().isEmpty()) return text == null ? "" : text;
        List<String> one = new ArrayList<String>();
        one.add(text);
        return translateBatch(one, key, region).get(0);
    }

    /** 批量翻译（一次请求最多 40 段 / 3500 字符，内部自动分批）。 */
    public static List<String> translateBatch(List<String> items, String key, String region) throws IOException {
        List<String> out = new ArrayList<String>();
        int i = 0;
        while (i < items.size()) {
            int end = i;
            int chars = 0;
            while (end < items.size() && end - i < MAX_ITEMS) {
                int len = items.get(end) == null ? 0 : items.get(end).length();
                if (end > i && chars + len > MAX_CHARS) break;
                chars += len;
                end++;
            }
            List<String> part = items.subList(i, end);
            out.addAll(request(part, key, region));
            i = end;
        }
        return out;
    }

    /** 把 Markdown 正文翻成中文，尽量保留标题、列表、代码块、表格结构。 */
    public static String translateMarkdown(String markdown, String key, String region) throws IOException {
        if (markdown == null || markdown.isEmpty()) return "";
        final String[] lines = markdown.replace("\r\n", "\n").split("\n", -1);
        // 每个逻辑块：raw 原样输出；table 逐格翻译；block 前缀 + 正文（连续普通行合并成一段）
        List<String> prefix = new ArrayList<String>();
        List<String> body = new ArrayList<String>();
        List<Integer> kinds = new ArrayList<Integer>();  // 0 raw, 1 block, 2 table
        boolean inFence = false;
        StringBuilder para = new StringBuilder();
        String paraPrefix = "";
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String trim = line.trim();
            if (inFence) {
                if (trim.startsWith("```") || trim.startsWith("~~~")) inFence = false;
                prefix.add("");
                body.add(line);
                kinds.add(0);
                continue;
            }
            if (trim.startsWith("```") || trim.startsWith("~~~")) {
                inFence = true;
                flushPara(prefix, body, kinds, para, paraPrefix);
                paraPrefix = "";
                prefix.add("");
                body.add(line);
                kinds.add(0);
                continue;
            }
            if (trim.isEmpty()) {
                flushPara(prefix, body, kinds, para, paraPrefix);
                paraPrefix = "";
                prefix.add("");
                body.add(line);
                kinds.add(0);
                continue;
            }
            if (trim.startsWith("|")) {
                flushPara(prefix, body, kinds, para, paraPrefix);
                paraPrefix = "";
                if (trim.matches("\\|?[\\s:|-]+\\|?")) {
                    prefix.add("");
                    body.add(line);
                    kinds.add(0);
                    continue;
                }
                String[] cells = line.split("\\|", -1);
                StringBuilder cellsText = new StringBuilder();
                for (int c = 1; c < cells.length - 1; c++) {
                    if (cellsText.length() > 0) cellsText.append('\u0001');
                    cellsText.append(cells[c].trim());
                }
                prefix.add("|");
                body.add(cellsText.toString());
                kinds.add(2);
                continue;
            }
            String[] pre = splitPrefix(line);
            if (!pre[0].trim().isEmpty()) {
                // 标题 / 列表 / 引用：单独成块，保留前缀
                flushPara(prefix, body, kinds, para, paraPrefix);
                paraPrefix = "";
                prefix.add(pre[0]);
                body.add(pre[1]);
                kinds.add(1);
                continue;
            }
            // 普通行：并入当前段落
            if (paraPrefix.isEmpty()) paraPrefix = pre[0];
            if (para.length() > 0) para.append(' ');
            para.append(pre[1]);
        }
        flushPara(prefix, body, kinds, para, paraPrefix);

        List<String> batch = new ArrayList<String>();
        List<Integer> at = new ArrayList<Integer>();
        for (int i = 0; i < body.size(); i++) {
            if (kinds.get(i) == 1 && translatable(body.get(i))) {
                batch.add(body.get(i));
                at.add(i);
            } else if (kinds.get(i) == 2) {
                String[] cells = body.get(i).split("\u0001", -1);
                for (int c = 0; c < cells.length; c++) {
                    if (translatable(cells[c])) {
                        batch.add(cells[c]);
                        at.add(i);
                    }
                }
            }
        }
        if (!batch.isEmpty()) {
            List<String> done = translateBatch(batch, key, region);
            int cursor = 0;
            for (int i = 0; i < body.size(); i++) {
                if (kinds.get(i) == 1 && translatable(body.get(i))) {
                    body.set(i, done.get(cursor++));
                } else if (kinds.get(i) == 2) {
                    String[] cells = body.get(i).split("\u0001", -1);
                    StringBuilder rebuilt = new StringBuilder();
                    for (int c = 0; c < cells.length; c++) {
                        String cell = cells[c];
                        if (translatable(cell)) cell = done.get(cursor++);
                        if (rebuilt.length() > 0) rebuilt.append('\u0001');
                        rebuilt.append(cell);
                    }
                    body.set(i, rebuilt.toString());
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < body.size(); i++) {
            if (i > 0) out.append('\n');
            if (kinds.get(i) == 0) {
                out.append(body.get(i));
            } else if (kinds.get(i) == 2) {
                out.append('|');
                for (String c : body.get(i).split("\u0001", -1)) out.append(' ').append(c.trim()).append(" |");
            } else {
                out.append(prefix.get(i)).append(body.get(i));
            }
        }
        return out.toString();
    }

    private static void flushPara(List<String> prefix, List<String> body, List<Integer> kinds,
                                  StringBuilder para, String paraPrefix) {
        if (para.length() == 0) return;
        prefix.add(paraPrefix);
        body.add(para.toString());
        kinds.add(1);
        para.setLength(0);
    }

    /** 拆出标题/列表/引用前缀，剩下的才是可翻译正文。 */
    private static String[] splitPrefix(String line) {
        String s = line;
        int indent = 0;
        while (indent < s.length() && (s.charAt(indent) == ' ' || s.charAt(indent) == '\t')) indent++;
        String spaces = s.substring(0, indent);
        String rest = s.substring(indent);
        int p = 0;
        while (p < rest.length() && rest.charAt(p) == '#') p++;
        if (p > 0 && p < rest.length() && rest.charAt(p) == ' ') {
            return new String[]{spaces + rest.substring(0, p + 1), rest.substring(p + 1)};
        }
        if (rest.length() > 1 && (rest.charAt(0) == '-' || rest.charAt(0) == '*' || rest.charAt(0) == '+')
                && rest.charAt(1) == ' ') {
            return new String[]{spaces + rest.substring(0, 2), rest.substring(2)};
        }
        if (rest.length() > 1 && rest.charAt(0) == '>' ) {
            int q = 0;
            while (q < rest.length() && rest.charAt(q) == '>') q++;
            while (q < rest.length() && rest.charAt(q) == ' ') q++;
            return new String[]{spaces + rest.substring(0, q), rest.substring(q)};
        }
        int d = 0;
        while (d < rest.length() && Character.isDigit(rest.charAt(d))) d++;
        if (d > 0 && d + 1 < rest.length() && rest.charAt(d) == '.' && rest.charAt(d + 1) == ' ') {
            return new String[]{spaces + rest.substring(0, d + 2), rest.substring(d + 2)};
        }
        return new String[]{spaces, rest};
    }

    private static List<String> request(List<String> part, String key, String region) throws IOException {
        Map<String, String> headers = new HashMap<String, String>();
        String url;
        if (hasKey(key)) {
            url = endpoint() + "/translate?api-version=3.0&from=en&to=" + TARGET;
            headers.put("Ocp-Apim-Subscription-Key", key.trim());
            if (region != null && !region.trim().isEmpty()) {
                headers.put("Ocp-Apim-Subscription-Region", region.trim());
            }
        } else {
            url = EDGE_API + "/translate?api-version=3.0&from=en&to=" + TARGET;
            headers.put("Authorization", "Bearer " + edgeToken());
        }
        headers.put("Content-Type", "application/json; charset=UTF-8");
        String body = Json.stringify(buildBody(part));
        String text = Http.postText(url, headers, body, "application/json; charset=UTF-8", 2 << 20);
        List<String> out = new ArrayList<String>();
        for (Object o : Json.arr(Json.parse(text))) {
            List<Object> tr = Json.arr(Json.obj(o).get("translations"));
            String s = "";
            if (!tr.isEmpty()) s = Json.str(Json.obj(tr.get(0)), "text", "");
            out.add(s);
        }
        if (out.size() != part.size()) {
            throw new IOException("翻译返回条数不匹配（期望 " + part.size() + "，实际 " + out.size() + "）");
        }
        return out;
    }

    private static List<Object> buildBody(List<String> part) {
        List<Object> body = new ArrayList<Object>();
        for (String s : part) {
            Map<String, Object> m = new java.util.LinkedHashMap<String, Object>();
            m.put("Text", s == null ? "" : s);
            body.add(m);
        }
        return body;
    }

    private static synchronized String edgeToken() throws IOException {
        long now = System.currentTimeMillis();
        if (edgeToken != null && now - edgeTokenAt < 8 * 60 * 1000L) return edgeToken;
        String token;
        try {
            token = Http.getText(EDGE_AUTH).trim();
        } catch (IOException e) {
            throw new IOException("微软翻译免费通道不可用（edge.microsoft.com 连接失败）。"
                    + "可到 Azure 免费创建 Translator 资源，把 Key 填到设置里后使用官方通道。原因：" + e.getMessage());
        }
        if (token.isEmpty() || token.startsWith("{") || token.length() < 40) {
            throw new IOException("微软翻译免费通道不可用（当前网络无法获取 Edge 令牌，常见于中国大陆网络）。"
                    + "请到 Azure 门户免费创建 Translator 资源（F0 层），把 Key 与区域填到设置里，即可使用微软翻译官方通道。");
        }
        edgeToken = token;
        edgeTokenAt = now;
        return token;
    }

    private static String endpoint() {
        String p = System.getProperty("cubelauncher.translator.endpoint");
        return p == null || p.trim().isEmpty() ? AZURE : p.trim();
    }

    /** 详情页译文缓存：<appDir>/translation-cache/<sha1>.txt */
    public static String cachedTranslateMarkdown(String markdown, String key, String region, File cacheDir)
            throws IOException {
        if (markdown == null || markdown.isEmpty()) return "";
        if (cacheDir == null) return translateMarkdown(markdown, key, region);
        String hash = Http.sha1OfText((hasKey(key) ? "key:" : "edge:") + TARGET + "\n" + markdown);
        File f = new File(cacheDir, hash + ".txt");
        if (f.isFile() && f.length() > 0) {
            return VersionMeta.readText(f);
        }
        String zh = translateMarkdown(markdown, key, region);
        try {
            if (!cacheDir.isDirectory()) cacheDir.mkdirs();
            FileOutputStream out = new FileOutputStream(f);
            out.write(zh.getBytes("UTF-8"));
            out.close();
        } catch (IOException ignored) {
        }
        return zh;
    }

    static String readQuiet(File f) {
        try {
            if (!f.isFile()) return "";
            FileInputStream in = new FileInputStream(f);
            byte[] b = new byte[(int) f.length()];
            int n = in.read(b);
            in.close();
            return new String(b, 0, Math.max(0, n), "UTF-8");
        } catch (IOException e) {
            return "";
        }
    }
}
