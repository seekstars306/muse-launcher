# Muse Launcher · Muse 多账号启动器

> **Fork 说明（does00/muse-launcher）**：本仓库是上游 [seekstars306/muse-launcher](https://github.com/seekstars306/muse-launcher) 的 fork，基于 v1.5.1，新增：① 抽屉账号长按拖动排序（或菜单上移/下移）；② Clash 端口探测改为 7890–7899 逐口判定协议（HTTP 先行，失败再试 SOCKS5），代理测活显示出口 IP / 国家 / 协议；③ 备份导出/导入（默认不含代理凭据，显式勾选才含；凭据以 Android Keystore AES/GCM 加密存储，首次启动自动迁移旧明文）；④ 应用内更新改为检查本 fork 的 Releases，安装前校验 Release 附带的 `.sha256`（无校验文件或对不上都拒绝安装）；⑤ GitHub Actions 自动构建，tag 发版缺失 keystore Secret 时直接失败（不回落 debug 签名）。上游不会自动同步，有新功能时手动同步。详见 [TESTING.md](TESTING.md)。

<p align="center">
  <a href="#简体中文">简体中文</a> · <a href="#english">English</a>
</p>

<p align="center">
  <img src="docs/screenshots/main.png" width="270" alt="Muse Launcher 主界面 / Main Screen">
</p>

<p align="center">
  <a href="../../releases"><img src="https://img.shields.io/badge/Release-v1.5.2-blue" alt="Release v1.5.2"></a>
  <img src="https://img.shields.io/badge/Android-10%2B-green" alt="Android 10+">
  <img src="https://img.shields.io/badge/System%20WebView-115%2B-orange" alt="System WebView 115+">
  <img src="https://img.shields.io/badge/Language-%E4%B8%AD%E6%96%87%20%7C%20English-purple" alt="Bilingual">
</p>

---

<a id="简体中文"></a>
## 简体中文

**把 muse.ai 网页版变成一个真正的 Android 应用**：每个账号一个完全隔离的运行环境、每个账号可配独立代理、支持全屏沉浸浏览与中英双语切换。原生壳 + WebView，轻量无广告、无任何数据上报。

### ✨ 为什么需要它

在桌面放一个 muse.ai 的「网页快捷方式」，点开是浏览器标签页：单账号、无隔离、切换登录要反复登出登入。

Muse Launcher 用 AndroidX WebView 的 **Multi-Profile** 能力，给每个账号一套**完全独立**的 Cookie / localStorage / 存储空间：

- 账号之间互不串数据，像一台手机开了 N 个互不相通的分身；
- 登录状态持久保留，切回来还是登录态；
- 每个账号可以走**不同的代理出口**，适配多账号运营场景。

### 📱 功能一览

| 功能 | 说明 |
|---|---|
| 🔐 多账号完全隔离 | 每账号独立 WebView Profile，Cookie / 存储 / 登录态互不相通 |
| ↕️ 账号拖动排序（fork） | 抽屉里长按账号行拖动排序；拖不动时用长按菜单（上移 / 下移 / 移到最前 / 最后），顺序持久保存 |
| 🌍 多语言支持（v1.5.1） | 全局设置支持切换 **跟随系统 / 简体中文 / English**，原生界面与 WebView 语言同步生效 |
| 🌐 每账号独立代理 | 支持 `http` / `https` / `socks5`，支持**带账密**的代理，切换账号即时生效；凭据以 Android Keystore AES/GCM 加密存储（fork） |
| 📡 代理测活 | 一键测试代理连通性（10 秒超时，显示耗时、**出口 IP / 国家 / 协议**），**测活通过才允许保存** |
| 🔌 Clash 端口探测 | 自动探测本机 Clash 端口 7890–7899，逐口判定 HTTP / SOCKS5 协议并按实测协议填入（fork） |
| 💾 备份导出 / 导入（fork） | 全局设置里导出/导入账号 JSON（名称 / 代理 / 顺序 / 标签 / 文字头像，不含登录态）；**默认不含代理凭据**，导出弹窗勾选才含；导入按 id 覆盖更新，不重复建号 |
| 🟢 登录状态识别 | 基于 muse.ai 登录会话 cookie 判断，匿名访问不会误判为已登录 |
| 🔍 搜索过滤 | 抽屉顶部搜索框，按**名称 + 标签**实时过滤列表和侧栏头像 |
| 🖼️ 图片头像 | 头像除 1–2 字符 / Emoji（自适应单行不截断）外，支持上传**图片或 SVG**（PNG / JPG / WebP / SVG，自动居中裁方存储） |
| 📌 桌面快捷方式 | 每个账号可在桌面创建独立快捷方式，**按侧栏命名显示账号头像图标**，点击直达该账号并自动全屏 |
| 🌗 日夜模式联动 | 侧栏与抽屉一键切换日间 / 夜间模式，**原生界面与 muse.ai 网页实时同步**并持久化 |
| ↩️ 外部页一键回 Muse | 在聊天中点外链跳转到非 muse.ai 网页时，自动浮出可拖动「返回 Muse」按钮，一键回到原对话 |
| 🎙️ 语音通话权限直通 | 应用获得系统麦克风权限后直接放行 muse.ai 语音通话，不再受浏览器站点权限拦截 |
| ⛶ 全屏沉浸与视频全屏 | 隐藏侧栏全屏浏览（左缘右滑或返回键唤回），并支持网页视频真全屏播放 |
| ⬇️ 媒体下载与自定义目录 | 支持 `blob:` / `data:` / `http(s):` 流式分块下载；默认自动归档到相册（`Pictures/Muse`、`Movies/Muse`）或 `Download/Muse`，支持自定义下载目录、实时进度/取消悬浮卡及长按图片保存 |
| 🔄 应用内一键在线更新 | 检查**本 fork 的 GitHub Releases**（自动复用账号代理），24 小时静默检查或手动检查，支持应用内流式下载；安装前校验 Release 附带的 `.sha256`，无校验文件或哈希对不上时拒绝安装（fork） |
| ⚙️ 统一全局设置 | 集中管理外观主题、界面语言、自动审批分级、主任务面板、默认下载目录与版本更新，精简抽屉底部功能区布局 |
| 🤖 4 档自动审批助手 | 默认关闭，支持 L0–L3 分级控制（含切号同步与全后台保活），优先永久允许，兼容动作动词权限卡与历史记录隔离 |
| 📋 跨账号主任务面板 | 全局设置内可选开启（默认关闭），实时汇总各账号待审核 / 进行中 / 已完成对话，点击直达对应会话并自动移除 |
| ⚡ 低资源占用 | 按设备内存动态控制 WebView 上限（2–3 个）、后台延迟 3 分钟自动回收非当前账号、空闲暂停 JS 定时器（保护语音通话与下载）、任务探针闲置零轮询、R8 精简至 ~1.4 MB |
| 📎 附件上传与空间支持 | 附件上传支持多选与 `ClipData` 解析、拍照临时文件自动清理，完整支持空间 iframe |
| 🕵️ UA 伪装 | 去除 WebView 标识，避免 muse.ai 误判为移动端而跳转应用商店 |
| 🧰 adb 自动化接口 | 提供一组 `am start` 参数，方便脚本批量管理账号 / 配置代理 |

### 🖼️ 界面预览

| 多账号抽屉（搜索过滤中） | 账号配置（头像 / 名称 / 代理 / 标签） | 全屏模式 |
|:---:|:---:|:---:|
| <img src="docs/screenshots/drawer.png" width="240"> | <img src="docs/screenshots/config.png" width="240"> | <img src="docs/screenshots/fullscreen.png" width="240"> |

### 📦 安装

1. 前往 [**Releases**](../../releases) 页面下载最新 `app-release.apk`（附带 `app-release.apk.sha256` 校验文件）；
2. 直接安装（需允许「安装未知来源应用」）；
3. 系统要求：
   - Android 10（API 29）及以上；
   - 系统 WebView ≥ 115（多账号隔离依赖；版本过旧时启动会提示先更新 WebView）。

### 🚀 快速上手

1. **添加账号**：点侧栏底部或抽屉里的 ➕，会新建一个独立无痕环境并自动打开 muse.ai；
2. **登录**：在页面里正常登录即可，登录态会持久保留在该账号的隔离环境中；
3. **配置账号**：抽屉里点某账号的 ⚙️ 进入配置页，可设置头像（文字或上传图片 / SVG）、名称、代理、标签；
4. **切换账号**：点侧栏头像或抽屉行即切，切换时会先应用该账号的代理；
5. **切换语言**：抽屉底部打开「全局设置」→「界面语言」，可选 `跟随系统` / `简体中文` / `English`；
6. **桌面快捷方式**：配置页底部「创建快捷方式」，系统弹窗确认后桌面出现该账号的图标，点击直达并全屏；
7. **删除账号**：抽屉里点 🗑️ 二次确认后删除，会同时清掉该账号的全部隔离数据，桌面快捷方式一并失效置灰。

#### 配置代理

在配置页的「代理」卡片中填入代理地址，支持以下格式：

```text
127.0.0.1:7890
http://127.0.0.1:7890
http://用户名:密码@1.2.3.4:3129
socks5://127.0.0.1:1080
```

- 点 **探测**：自动探测本机 Clash 端口 7890–7899，逐口判定 HTTP / SOCKS5 协议并按实测协议填入（纯 SOCKS5 口会填 `socks5://`）；
- 点 **测活**：临时应用该代理访问探针地址，返回「连接成功（耗时）· 协议 · 出口 IP（国家）/ 失败原因 / 超时」；
- **留空**表示跟随系统网络（系统开了 VPN/TUN 时即走 TUN）；
- 保存前会自动测活，**测活不通过的代理不会被保存**。

### 🤖 adb 自动化接口（仅 Debug 构建生效）

```bash
adb shell am start -n com.seekstars.muselauncher/.MainActivity \
  --el open_config 3 \
  --es proxy_preset 'http://user:pass@1.2.3.4:3129' \
  --ez proxy_save true
```

常用参数：`--ez show_drawer true`、`--el start_account <id>`、`--ez fullscreen true/false`、`--ez dark_theme true/false`、`--el open_config <id>`、`--es proxy_preset '<url>'`、`--ez proxy_autotest true`、`--ez proxy_save true`、`--es search_query '<kw>'`、`--ez add_account true`、`--el del_account <id>`、`--ez dump_auth true`。

### 🛠️ 本地构建

```bash
# 要求：JDK 17，Android SDK（compileSdk 34）
./gradlew testDebugUnitTest
./gradlew assembleRelease   # 输出 app/build/outputs/apk/release/
./gradlew assembleDebug
```

### 🔒 隐私与免责声明

- 应用**不包含任何统计、上报或第三方 SDK**（仅 AndroidX WebKit / AppCompat 与 AndroidSVG）；
- 系统备份已禁用（`allowBackup=false`），卸载即彻底清除本机隔离数据；
- 本项目是面向 muse.ai 网页版的个人效率工具，与 Meta / muse.ai 官方无关。使用时请遵守目标站点的服务条款与当地法律法规。

---

<a id="english"></a>
## English

**Turn the muse.ai web app into a true multi-account Android app**: every account runs in a completely isolated WebView profile with its own proxy, custom avatar, fullscreen mode, and built-in Chinese/English UI switching. Lightweight native shell + AndroidX WebView, zero ads, zero telemetry.

### ✨ Highlights

| Feature | Description |
|---|---|
| 🔐 True Account Isolation | Dedicated AndroidX WebView `Profile` per account — cookies, storage, and login sessions never mix |
| 🌍 Multi-Language Support (v1.5.1) | Switch between **System / 简体中文 / English** in Global Settings; syncs with both native UI and WebView |
| 🌐 Per-Account Proxy | Supports `http` / `https` / `socks5` (including credentials), applied automatically when switching accounts |
| 📡 Proxy Health Check & Clash Detection | One-tap local Clash port detection (`7890` / `7891` / `7892`) and 10s connectivity test before saving |
| 🟢 Session Status Indicator | Detects active `muse.ai` login sessions via `hatch_sess` cookie without false positives |
| 🖼️ Custom Avatars & Home Shortcuts | 1–2 chars / Emoji or PNG / JPG / WebP / SVG avatars; pin direct-to-fullscreen home screen shortcuts per account |
| 🌗 Dark / Light Theme Sync | One-tap toggle synced in real time with `muse.ai` web pages |
| ⚙️ Unified Global Settings | Centralized settings for theme, language, 4-level Auto-Approve Assistant (L0–L3), optional cross-account Task Board, download folder, and in-app GitHub Releases updater |
| ⬇️ Media Downloads & Floating Return | Streamed downloads (`blob:` / `data:` / `http(s):`) to Gallery or custom folder, long-press image save, and floating "Back to Muse" button on external links |
| ⚡ Low Resource Footprint | Memory-aware WebView LRU cap, 3-minute idle eviction, JS timer pause when idle (protecting voice calls & downloads), and R8-shrunk APK (~1.4 MB) |

### 📦 Installation

1. Download the latest `MuseLauncher-v1.5.1.apk` from [**Releases**](../../releases).
2. Install the APK (enable "Install unknown apps" if prompted).
3. Requirements:
   - Android 10 (API 29) or higher
   - Android System WebView 115 or higher (required for `Multi-Profile` isolation)

### 🚀 Quick Start

1. Tap **+** in the sidebar or drawer to create a new isolated account environment and open `muse.ai`.
2. Tap ⚙️ on any account row to configure its avatar, name, proxy (`127.0.0.1:7890`, `http://user:pass@host:port`, `socks5://...`), tags, or pin a home screen shortcut.
3. Open **Global Settings** at the bottom of the drawer to switch **Language** (`System` / `简体中文` / `English`), toggle theme, configure Auto-Approve (L0–L3), enable Task Board, pick a download folder, or check for updates.

### 🛠️ Build from Source

```bash
# Requires JDK 17 and Android SDK (compileSdk 34)
./gradlew testDebugUnitTest
./gradlew assembleRelease   # outputs app/build/outputs/apk/release/
./gradlew assembleDebug
```

### 🔒 Privacy & Disclaimer

- No analytics, tracking, or third-party ad SDKs.
- Cloud backup is disabled (`allowBackup=false`); uninstalling removes all local account profiles.
- Unofficial personal productivity tool for `muse.ai`, not affiliated with Meta / `muse.ai`. Please comply with the target service's Terms of Service and local laws.

---

## 📄 License

[MIT](LICENSE)

## 🔗 Links / 相关链接

- [Muse Launcher for Windows](https://github.com/seekstars306/muse-launcher-windows) — Windows WPF + WebView2 multi-account launcher / 对应的 Windows 版
- [LINUX DO](https://linux.do/) — Community & feedback / 交流与反馈社区
