package com.seekstars.muselauncher;

import android.util.Log;

import androidx.webkit.ProxyConfig;
import androidx.webkit.ProxyController;
import androidx.webkit.WebViewFeature;

import java.util.concurrent.Executor;

/**
 * 按账号应用/清除 WebView 代理。
 * ProxyController 是 App 级全局开关，本应用同一时刻只有一个账号在前台，切换时应用对应代理即可。
 * proxy 为空表示清除覆盖，走系统网络。
 *
 * 已知限制（P0-2）：ProxyController 全局只有一个生效值，同一时刻只能有一个
 * 账号的代理在生效。后天保活的后台 WebView（L2/L3 或有进行中任务）页面里
 * 的 JS 轮询、自动审批点击仍会继续发请求，用的就是当前前台账号的代理 ——
 * 这是 ProxyController 的设计决定的，代码层面无法让两个代理同时生效。
 * 因此本类的使用纪律是：
 * 1. 任何账号的 WebView 被激活 / 加载前，先用 applyForAccount() 按该账号
 *    重设代理（先设代理，再加载，顺序不能反）；
 * 2. 绝不向非当前账号的 WebView 注入会触发网络请求的 JS（自动审批、任务探针
 *    的同步只注入当前 WebView，后台的等切回来或下次页面加载时再同步）；
 * 3. 每次应用代理都记一条日志（账号 id + 脱敏后的代理，不含账密），真机
 *    验收时可对照 FlClash 连接记录核对。
 * 完整隔离仍需真机验收，步骤见仓库根目录 TESTING.md。
 */
public class ProxyHelper {

    private static ProxyController controller;
    private static final Executor EXEC = Runnable::run;
    /** 记录最近一次已下发给 ProxyController 的归一化值，避免 onResume 重复重置网络栈 */
    private static String lastApplied;
    /** 最近一次应用代理的账号 id（-1 表示未指定账号的通用调用） */
    private static long lastAppliedAccountId = -1;

    private ProxyHelper() {
    }

    public static boolean supported() {
        return WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE);
    }

    public static void apply(String proxy) {
        applyForAccount(-1L, proxy);
    }

    /**
     * 按账号应用代理：先设代理，再由调用方加载/激活该账号的 WebView。
     * 记一条脱敏日志（账号 id + 协议/主机/端口，绝不含账密）。
     */
    public static void applyForAccount(long accountId, String proxy) {
        if (!supported()) return;
        String trimmed = proxy == null ? "" : proxy.trim();
        String target = trimmed.isEmpty() ? "" : normalize(trimmed);
        if (target.equals(lastApplied) && accountId == lastAppliedAccountId) return;
        try {
            if (controller == null) controller = ProxyController.getInstance();
            if (target.isEmpty()) {
                controller.clearProxyOverride(EXEC, () -> {
                });
                lastApplied = "";
            } else {
                ProxyConfig config = new ProxyConfig.Builder()
                        .addProxyRule(target)
                        .addDirect()
                        .build();
                controller.setProxyOverride(config, EXEC, () -> {
                });
                lastApplied = target;
            }
            lastAppliedAccountId = accountId;
            Log.i("MuseProxy", "apply id=" + accountId + " proxy=" + sanitizeForLog(target));
        } catch (Exception ignored) {
        }
    }

    /** 最近一次应用代理的账号 id（测试/日志用）。 */
    public static long getLastAppliedAccountId() {
        return lastAppliedAccountId;
    }

    /** 脱敏：只保留协议 + 主机 + 端口，去掉 user:pass@，空代理显示 (direct)。 */
    public static String sanitizeForLog(String proxy) {
        if (proxy == null || proxy.trim().isEmpty()) return "(direct)";
        String p = proxy.trim();
        int at = p.indexOf('@');
        if (at < 0) return p;
        int scheme = p.indexOf("://");
        String head = scheme >= 0 ? p.substring(0, scheme + 3) : "";
        return head + p.substring(at + 1);
    }

    /** 统一代理地址格式：补全 scheme（默认 http） */
    public static String normalize(String p) {
        String lower = p.toLowerCase();
        if (lower.startsWith("http://") || lower.startsWith("https://")
                || lower.startsWith("socks5://") || lower.startsWith("socks4://")) {
            return p;
        }
        return "http://" + p;
    }
}
