package com.cubelauncher.core;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 资源索引（assets/indexes/*.json）解析、下载与 legacy/virtual 资源映射。 */
public final class Assets {

    private Assets() {
    }

    public static final String OBJECT_BASE = "https://resources.download.minecraft.net/";

    public static Map<String, Object> loadIndex(File indexFile) throws IOException {
        return Json.parseObject(VersionMeta.readText(indexFile));
    }

    /** 生成资源对象下载任务（几千个小文件，交给并发下载器）。 */
    public static List<DownloadTask> tasks(Map<String, Object> index, GamePaths paths) {
        List<DownloadTask> list = new ArrayList<DownloadTask>();
        Map<String, Object> objects = Json.obj(index.get("objects"));
        for (Map.Entry<String, Object> e : objects.entrySet()) {
            Map<String, Object> o = Json.obj(e.getValue());
            String hash = Json.str(o, "hash");
            if (hash == null || hash.length() < 3) continue;
            long size = Json.num(o, "size", -1);
            File dest = paths.assetObject(hash);
            if (dest.isFile() && dest.length() == size) continue; // 已存在且大小一致，省一次 SHA-1
            list.add(new DownloadTask("资源 " + e.getKey(), OBJECT_BASE + hash.substring(0, 2) + "/" + hash,
                    dest, hash, size));
        }
        return list;
    }

    /** 统计索引里声明的资源总量，用于界面显示下载体积。 */
    public static long totalSize(Map<String, Object> index) {
        long total = 0;
        for (Object v : Json.obj(index.get("objects")).values()) {
            total += Math.max(0, Json.num(Json.obj(v), "size", 0));
        }
        return total;
    }

    /**
     * 旧版本资源兼容：virtual 索引需要复制到 assets/virtual/&lt;indexId&gt;/；
     * map_to_resources 的版本需要复制到 游戏目录/resources/。
     */
    public static int mapLegacy(Map<String, Object> index, GamePaths paths, String indexId,
                               boolean virtual, boolean mapToResources, ProgressListener listener)
            throws IOException {
        if (!virtual && !mapToResources) return 0;
        int copied = 0;
        File virtualRoot = new File(paths.assetVirtualDir(), indexId);
        File resourcesRoot = new File(paths.root, "resources");
        Map<String, Object> objects = Json.obj(index.get("objects"));
        for (Map.Entry<String, Object> e : objects.entrySet()) {
            String hash = Json.str(Json.obj(e.getValue()), "hash");
            if (hash == null) continue;
            File src = paths.assetObject(hash);
            if (!src.isFile()) continue;
            if (virtual) {
                File dst = new File(virtualRoot, e.getKey());
                if (copyIfNeeded(src, dst)) copied++;
            }
            if (mapToResources) {
                File dst = new File(resourcesRoot, e.getKey());
                if (copyIfNeeded(src, dst)) copied++;
            }
        }
        if (listener != null && copied > 0) listener.onLog("已映射旧版资源 " + copied + " 个");
        return copied;
    }

    private static boolean copyIfNeeded(File src, File dst) throws IOException {
        if (dst.isFile() && dst.length() == src.length()) return false;
        File parent = dst.getParentFile();
        if (parent != null) parent.mkdirs();
        InputStream in = new FileInputStream(src);
        OutputStream out = new FileOutputStream(dst);
        byte[] buf = new byte[64 * 1024];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        out.close();
        return true;
    }
}
