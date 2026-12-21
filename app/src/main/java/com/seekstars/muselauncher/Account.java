package com.seekstars.muselauncher;

import java.util.ArrayList;
import java.util.List;

public class Account {
    public final long id;
    public String name;
    /** 文字头像：1-2 个字符或 emoji，默认 "m"；设置图片头像后作为图片清除时的回退 */
    public String avatar = "m";

    /** 图片头像：true 时使用 AvatarStore 保存的 acct_<id>.png（照片/SVG 转换而来） */
    public boolean hasImage;

    /** 桌面快捷方式令牌：创建 pinned shortcut 时生成，启动时校验（防第三方 intent 冒开账号） */
    public String shortcutToken;
    /** 代理地址，空 = 跟随系统网络 */
    public String proxy = "";
    /** 标签（侧栏可按标签搜索） */
    public List<String> tags = new ArrayList<>();
    /** 登录态：运行时从 CookieManager 探测，不持久化 */
    public boolean logged;
    /** 周额已用百分比（0~100，-1 表示尚未探测） */
    public int weeklyPercentUsed = -1;
    /** 周额重置时间戳（Unix 毫秒，0 表示未知） */
    public long weeklyResetAtMs;
    /** 额外使用额度余额（-1 表示尚未探测） */
    public long topupBalance = -1L;
    /** Muse 返回的额外额度展示文案（如「已使用 0%（剩余 310 亿个词元）」），用于准确换算 xxxB */
    public String topupLabel = "";
    /** 是否处于休眠组（已退出登录、移出左侧栏，仅在侧栏「休眠组」点击「登录」后移出并唤醒） */
    public boolean hibernated;

    public Account(long id, String name) {
        this.id = id;
        this.name = name;
    }
}
