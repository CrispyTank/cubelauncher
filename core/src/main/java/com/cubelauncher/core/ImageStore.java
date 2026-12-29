package com.cubelauncher.core;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/** 图标 / 画廊图片的磁盘缓存（按 URL 的 SHA-1 命名，永久复用）。 */
public final class ImageStore {

    private ImageStore() {
    }

    public static File cacheFile(String url, File cacheDir) {
        return new File(cacheDir, Http.sha1OfText(url == null ? "" : url) + ".img");
    }

    /**
     * 把图片转成 PNG 再返回（用于桌面端：Java 自带 ImageIO 不能解 WebP）。
     * 依次尝试 wsrv.nl 与 images.weserv.nl 两个同源镜像的转换接口。
     */
    public static byte[] png(String url, File cacheDir, int maxSize) throws IOException {
        String key = "png:" + maxSize + ":" + url;
        File f = new File(cacheDir, Http.sha1OfText(key) + ".png");
        if (f.isFile() && f.length() > 0) return VersionMeta.readBytes(f);
        IOException last = null;
        String[] bases = {"https://wsrv.nl", "https://images.weserv.nl"};
        for (String base : bases) {
            try {
                String proxied = base + "/?url=" + enc(url) + "&output=png&w=" + maxSize;
                byte[] data = Http.getBytes(proxied, null, 12 << 20);
                if (data.length < 100) throw new IOException("转换返回内容过小");
                try {
                    if (!cacheDir.isDirectory()) cacheDir.mkdirs();
                    FileOutputStream out = new FileOutputStream(f);
                    out.write(data);
                    out.close();
                } catch (IOException ignored) {
                }
                return data;
            } catch (IOException e) {
                last = e;
            }
        }
        throw last != null ? last : new IOException("图片转换失败");
    }

    private static String enc(String s) {
        try {
            return URLEncoder.encode(s == null ? "" : s, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return "";
        }
    }

    public static byte[] get(String url, File cacheDir) throws IOException {
        if (url == null || url.trim().isEmpty()) throw new IOException("图片地址为空");
        File f = cacheFile(url, cacheDir);
        if (f.isFile() && f.length() > 0) {
            byte[] b = VersionMeta.readBytes(f);
            if (b.length > 0) return b;
        }
        byte[] data = Http.getBytes(url.trim(), null, 8 << 20);
        try {
            if (cacheDir != null && !cacheDir.isDirectory()) cacheDir.mkdirs();
            FileOutputStream out = new FileOutputStream(f);
            out.write(data);
            out.close();
        } catch (IOException ignored) {
        }
        return data;
    }
}
