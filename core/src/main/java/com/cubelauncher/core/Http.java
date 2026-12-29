package com.cubelauncher.core;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * 基于 HttpURLConnection 的网络层：桌面 JVM 与 Android 都能用（不依赖 java.net.http）。
 * 所有下载都会边写边算 SHA-1，校验失败抛 {@link ChecksumException}，由上层切换到下一个镜像。
 */
public final class Http {

    public static final String USER_AGENT = "CubeLauncher/1.0 (Minecraft launcher; +https://github.com/)";
    private static int timeoutMs = 20000;

    private Http() {
    }

    public static void setTimeoutMs(int ms) {
        timeoutMs = Math.max(3000, ms);
    }

    public static String getText(String url) throws IOException {
        byte[] b = getBytes(url, 4 << 20);
        return new String(b, "UTF-8");
    }

    public static String getText(String url, java.util.Map<String, String> headers) throws IOException {
        return new String(getBytes(url, headers, 4 << 20), "UTF-8");
    }

    /** 发送字符串请求体（JSON / form），返回响应文本。 */
    public static String postText(String url, java.util.Map<String, String> headers, String body,
                                  String contentType, int maxBytes) throws IOException {
        IOException last = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            HttpURLConnection conn = null;
            try {
                conn = open(url);
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", contentType == null
                        ? "application/json; charset=UTF-8" : contentType);
                if (headers != null) {
                    for (java.util.Map.Entry<String, String> e : headers.entrySet()) {
                        conn.setRequestProperty(e.getKey(), e.getValue());
                    }
                }
                byte[] data = body == null ? new byte[0] : body.getBytes("UTF-8");
                conn.setFixedLengthStreamingMode(data.length);
                OutputStream out = conn.getOutputStream();
                out.write(data);
                out.flush();
                out.close();
                int code = conn.getResponseCode();
                InputStream in = code / 100 == 2 ? conn.getInputStream() : conn.getErrorStream();
                ByteArrayOutputStream bufOut = new ByteArrayOutputStream(32 * 1024);
                if (in != null) {
                    byte[] buf = new byte[32 * 1024];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        bufOut.write(buf, 0, n);
                        if (bufOut.size() > maxBytes) break;
                    }
                    in.close();
                }
                String text = new String(bufOut.toByteArray(), "UTF-8");
                if (code / 100 != 2) {
                    throw new IOException("HTTP " + code + " " + shorten(text));
                }
                return text;
            } catch (IOException e) {
                last = e;
                sleep(300L * (attempt + 1));
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        throw last != null ? last : new IOException("请求失败 " + url);
    }

    private static String shorten(String s) {
        if (s == null) return "";
        String t = s.replace('\n', ' ').trim();
        return t.length() > 180 ? t.substring(0, 180) + "…" : t;
    }

    public static byte[] getBytes(String url, int maxBytes) throws IOException {
        return getBytes(url, null, maxBytes);
    }

    public static byte[] getBytes(String url, java.util.Map<String, String> headers, int maxBytes) throws IOException {
        IOException last = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            HttpURLConnection conn = null;
            try {
                conn = open(url);
                if (headers != null) {
                    for (java.util.Map.Entry<String, String> e : headers.entrySet()) {
                        conn.setRequestProperty(e.getKey(), e.getValue());
                    }
                }
                int code = conn.getResponseCode();
                if (code / 100 != 2) {
                    throw new IOException("HTTP " + code + " " + url);
                }
                InputStream in = conn.getInputStream();
                ByteArrayOutputStream out = new ByteArrayOutputStream(64 * 1024);
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    if (out.size() > maxBytes) throw new IOException("响应超过上限 " + maxBytes + " 字节");
                }
                in.close();
                return out.toByteArray();
            } catch (IOException e) {
                last = e;
                sleep(400L * (attempt + 1));
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        throw last != null ? last : new IOException("请求失败 " + url);
    }

    /**
     * 下载单个文件。若目标文件已存在且 SHA-1 匹配则直接返回 SKIPPED。
     */
    public static Result download(String url, File target, String sha1, long size, ProgressListener listener,
                                 String label) throws IOException {
        if (target.isFile() && target.length() > 0) {
            if (sha1 == null || sha1.isEmpty()) {
                if (size <= 0 || target.length() == size) {
                    return Result.SKIPPED;
                }
            } else if (sha1.equalsIgnoreCase(sha1Of(target))) {
                return Result.SKIPPED;
            }
        }
        File parent = target.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
            throw new IOException("无法创建目录 " + parent);
        }
        File tmp = new File(target.getPath() + ".part");
        HttpURLConnection conn = null;
        try {
            conn = open(url);
            conn.setRequestProperty("Accept-Encoding", "identity");
            int code = conn.getResponseCode();
            if (code / 100 != 2) throw new IOException("HTTP " + code + " " + url);
            long total = contentLength(conn);
            if (total <= 0) total = size;
            InputStream in = conn.getInputStream();
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            OutputStream out = new FileOutputStream(tmp);
            byte[] buf = new byte[128 * 1024];
            long done = 0;
            int n;
            long lastPublish = 0;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                md.update(buf, 0, n);
                done += n;
                long now = System.currentTimeMillis();
                if (listener != null && now - lastPublish > 120) {
                    lastPublish = now;
                    listener.onTaskProgress(label, done, total > 0 ? total : done);
                }
            }
            out.flush();
            out.close();
            in.close();
            String digest = toHex(md.digest());
            if (sha1 != null && !sha1.isEmpty() && !sha1.equalsIgnoreCase(digest)) {
                tmp.delete();
                throw new ChecksumException("SHA-1 不匹配（期望 " + sha1 + "，实际 " + digest + "）");
            }
            if (target.exists() && !target.delete()) {
                throw new IOException("无法覆盖旧文件 " + target);
            }
            if (!tmp.renameTo(target)) {
                // 部分文件系统不支持原子重命名，退化为复制
                copy(tmp, target);
                tmp.delete();
            }
            if (listener != null) listener.onTaskProgress(label, done, done);
            return Result.DOWNLOADED;
        } catch (ChecksumException e) {
            throw e;
        } catch (Exception e) {
            tmp.delete();
            if (e instanceof IOException) throw (IOException) e;
            throw new IOException(e.toString(), e);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /** Android 低版本没有 getContentLengthLong，这里统一退化处理。 */
    private static long contentLength(HttpURLConnection conn) {
        String h = conn.getHeaderField("Content-Length");
        if (h != null && !h.isEmpty()) {
            try {
                return Long.parseLong(h.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        try {
            return conn.getContentLengthLong();
        } catch (Throwable ignored) {
            return -1;
        }
    }

    public static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(timeoutMs);
        conn.setReadTimeout(timeoutMs * 2);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", USER_AGENT);
        conn.setRequestProperty("Accept", "*/*");
        return conn;
    }

    public static String sha1Of(File f) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            InputStream in = new java.io.FileInputStream(f);
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            in.close();
            return toHex(md.digest());
        } catch (Exception e) {
            return "";
        }
    }

    public static String sha1OfText(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            md.update(text.getBytes("UTF-8"));
            return toHex(md.digest());
        } catch (Exception e) {
            return "";
        }
    }

    public static String toHex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) {
            sb.append(Character.forDigit((x >> 4) & 0xF, 16));
            sb.append(Character.forDigit(x & 0xF, 16));
        }
        return sb.toString().toLowerCase(Locale.ROOT);
    }

    private static void copy(File from, File to) throws IOException {
        InputStream in = new java.io.FileInputStream(from);
        OutputStream out = new FileOutputStream(to);
        byte[] buf = new byte[64 * 1024];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        out.close();
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public enum Result {DOWNLOADED, SKIPPED}

    public static class ChecksumException extends IOException {
        public ChecksumException(String msg) {
            super(msg);
        }
    }
}
