package com.seekstars.muselauncher;

import org.json.JSONObject;

/**
 * 代理测活的出口 IP 查询结果（ip-api.com/json，无需 key）。
 * 纯 Java 解析，可单元测试；网络请求本身走测活用的同一个 WebView，
 * 因此走同一代理（含 407 账密应答），不会绕过代理直连。
 */
public final class ExitIpInfo {

    public final String ip;
    public final String country;

    public ExitIpInfo(String ip, String country) {
        this.ip = ip;
        this.country = country == null ? "" : country;
    }

    /** 解析 ip-api.com 的 JSON：{"status":"success","query":"1.2.3.4","country":"Japan"} */
    public static ExitIpInfo parse(String json) {
        if (json == null) return null;
        try {
            JSONObject o = new JSONObject(json.trim());
            if (!"success".equals(o.optString("status", "success"))) return null;
            String ip = o.optString("query", "").trim();
            if (ip.isEmpty()) return null;
            return new ExitIpInfo(ip, o.optString("country", "").trim());
        } catch (Exception e) {
            return null;
        }
    }

    /** 显示用："1.2.3.4 (日本)"，国家未知时只有 IP。 */
    public static String display(String ip, String country) {
        if (country == null || country.isEmpty()) return ip;
        return ip + " (" + country + ")";
    }

    public String display() {
        return display(ip, country);
    }
}
