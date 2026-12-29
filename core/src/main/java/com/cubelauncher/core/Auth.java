package com.cubelauncher.core;

import java.nio.charset.Charset;
import java.util.UUID;

/** 登录会话。当前版本内置离线登录（用户名 → 稳定 UUID），微软正版登录接口预留。 */
public final class Auth {

    public static final class Session {
        public final String username;
        public final String uuid;          // 32 位无连字符
        public final String accessToken;
        public final String userType;      // legacy / msa
        public final String xuid;
        public final boolean online;

        public Session(String username, String uuid, String accessToken, String userType, String xuid,
                       boolean online) {
            this.username = username;
            this.uuid = uuid;
            this.accessToken = accessToken;
            this.userType = userType;
            this.xuid = xuid == null ? "" : xuid;
            this.online = online;
        }

        public String uuidDashed() {
            if (uuid == null || uuid.length() != 32) return uuid;
            return uuid.substring(0, 8) + "-" + uuid.substring(8, 12) + "-" + uuid.substring(12, 16) + "-"
                    + uuid.substring(16, 20) + "-" + uuid.substring(20);
        }
    }

    private Auth() {
    }

    /** 离线模式：UUID = MD5("OfflinePlayer:" + name)，与官方离线行为一致。 */
    public static Session offline(String username) {
        String name = username == null || username.trim().isEmpty() ? "Player" : username.trim();
        UUID id = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(Charset.forName("UTF-8")));
        String hex = id.toString().replace("-", "");
        return new Session(name, hex, "0", "legacy", "", false);
    }
}
