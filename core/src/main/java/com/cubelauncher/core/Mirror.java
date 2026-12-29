package com.cubelauncher.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 下载源（镜像）定义。
 *
 * <p>官方地址形如 https://piston-meta.mojang.com/mc/game/version_manifest_v2.json，
 * 镜像则把「域名」替换成根地址：BMCLAPI 还额外把 libraries.minecraft.net 映射到 /maven/、
 * resources.download.minecraft.net 映射到 /assets/。</p>
 *
 * <p>每个地址都会同时生成「镜像地址 + 官方地址」两个候选，SHA-1 校验失败会自动回落官方，
 * 因此即使某个镜像路径规则猜错，安装也不会中断，只是慢一点。</p>
 */
public final class Mirror {

    public final String id;
    public final String name;
    public final String baseUrl;
    public final boolean official;
    /** 部分镜像（如校园网镜像）有额外路径前缀，可在设置里改。 */
    public final String pathPrefix;

    public Mirror(String id, String name, String baseUrl, boolean official) {
        this(id, name, baseUrl, official, "");
    }

    public Mirror(String id, String name, String baseUrl, boolean official, String pathPrefix) {
        this.id = id;
        this.name = name;
        this.baseUrl = trimSlash(baseUrl);
        this.official = official;
        this.pathPrefix = pathPrefix == null ? "" : trimSlash(pathPrefix);
    }

    public static final String OFFICIAL_MANIFEST =
            "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    public static final String LEGACY_MANIFEST =
            "https://launchermeta.mojang.com/mc/game/version_manifest.json";

    public static final Mirror OFFICIAL =
            new Mirror("official", "官方源（Mojang）", "", true);

    /** 内置镜像，顺序即设置界面的排列顺序。 */
    public static final List<Mirror> BUILTIN = Collections.unmodifiableList(Arrays.asList(
            OFFICIAL,
            new Mirror("bmclapi", "BMCLAPI（bangbang93）", "https://bmclapi2.bangbang93.com", false),
            new Mirror("hkmc_main", "HKMC 主线路", "https://bsmirror.hkmc.online", false),
            new Mirror("hkmc_eo", "HKMC EO 线路", "https://mirror.hkmc.online", false),
            new Mirror("ferris", "Ferris（Cloudflare R2）", "https://granodiorite.ferris.love", false),
            new Mirror("fastmirror", "FastMirror", "https://download.fastmirror.net", false),
            new Mirror("cernet", "CERNET 校园网镜像", "https://mirrors.cernet.edu.cn", false, "/minecraft")
    ));

    public static Mirror byId(String id) {
        for (Mirror m : BUILTIN) {
            if (m.id.equals(id)) return m;
        }
        return OFFICIAL;
    }

    public String manifestUrl() {
        return rewrite(OFFICIAL_MANIFEST);
    }

    /**
     * 把官方 URL 改写成镜像 URL。官方源原样返回；无法识别的域名返回 null（调用方只走官方）。
     */
    public String rewrite(String officialUrl) {
        if (officialUrl == null) return null;
        if (official) return officialUrl;
        String u = officialUrl.trim();
        if (!u.startsWith("http")) return null;
        String rest;
        String path;
        int schemeEnd = u.indexOf("://");
        String afterScheme = u.substring(schemeEnd + 3);
        int slash = afterScheme.indexOf('/');
        String host = slash < 0 ? afterScheme : afterScheme.substring(0, slash);
        path = slash < 0 ? "/" : afterScheme.substring(slash);
        host = host.toLowerCase();

        if (host.equals("piston-meta.mojang.com") || host.equals("launchermeta.mojang.com")
                || host.equals("piston-data.mojang.com") || host.equals("launcher.mojang.com")
                || host.equals("resources.download.minecraft.net") || host.equals("libraries.minecraft.net")
                || host.equals("maven.fabricmc.net") || host.equals("meta.fabricmc.net")
                || host.equals("files.minecraftforge.net") || host.equals("maven.minecraftforge.net")
                || host.equals("maven.neoforged.net")) {
            if (host.equals("libraries.minecraft.net") || host.equals("maven.fabricmc.net")
                    || host.equals("maven.minecraftforge.net") || host.equals("maven.neoforged.net")) {
                rest = "/maven" + path;
            } else if (host.equals("resources.download.minecraft.net")) {
                rest = "/assets" + path;
            } else if (host.equals("meta.fabricmc.net")) {
                rest = "/fabric-meta" + path;
            } else {
                rest = path;
            }
            return baseUrl + pathPrefix + rest;
        }
        // 未知域名：直接把协议+主机换成镜像根，保留路径（最朴素的替换方式）
        return baseUrl + pathPrefix + path;
    }

    /** 返回候选地址列表：镜像优先，其次官方；自动去重。 */
    public List<String> candidates(String officialUrl, boolean allowOfficialFallback) {
        Set<String> set = new LinkedHashSet<String>();
        if (!official) {
            String m = rewrite(officialUrl);
            if (m != null) set.add(m);
        }
        if (allowOfficialFallback || official) set.add(officialUrl);
        return new ArrayList<String>(set);
    }

    public String displayName() {
        return name;
    }

    @Override
    public String toString() {
        return name;
    }

    private static String trimSlash(String s) {
        if (s == null) return "";
        String r = s.trim();
        while (r.endsWith("/")) r = r.substring(0, r.length() - 1);
        return r;
    }
}
