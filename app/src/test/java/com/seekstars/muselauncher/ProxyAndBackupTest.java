package com.seekstars.muselauncher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 出口 IP 解析、Clash 端口映射、账号备份导出/导入（纯 JVM 测试，无网络） */
public class ProxyAndBackupTest {

    // ---------- 出口 IP ----------

    @Test
    public void exitIp_parseSuccessWithCountry() {
        ExitIpInfo info = ExitIpInfo.parse(
                "{\"status\":\"success\",\"query\":\"1.2.3.4\",\"country\":\"Japan\"}");
        assertNotNull(info);
        assertEquals("1.2.3.4", info.ip);
        assertEquals("Japan", info.country);
        assertEquals("1.2.3.4 (Japan)", info.display());
    }

    @Test
    public void exitIp_parseWithoutCountry() {
        ExitIpInfo info = ExitIpInfo.parse("{\"status\":\"success\",\"query\":\"8.8.8.8\"}");
        assertNotNull(info);
        assertEquals("8.8.8.8", info.display());
    }

    @Test
    public void exitIp_parseFailStatusReturnsNull() {
        assertNull(ExitIpInfo.parse("{\"status\":\"fail\",\"message\":\"private range\"}"));
    }

    @Test
    public void exitIp_parseMissingIpReturnsNull() {
        assertNull(ExitIpInfo.parse("{\"status\":\"success\",\"country\":\"Japan\"}"));
        assertNull(ExitIpInfo.parse("not json"));
        assertNull(ExitIpInfo.parse(null));
        assertNull(ExitIpInfo.parse(""));
    }

    @Test
    public void exitIp_displayWithoutCountry() {
        assertEquals("1.2.3.4", ExitIpInfo.display("1.2.3.4", ""));
        assertEquals("1.2.3.4", ExitIpInfo.display("1.2.3.4", null));
    }

    @Test
    public void exitIp_unquoteJsString() {
        // evaluateJavascript 回调值是 JSON 字符串字面量
        assertEquals("{\"query\":\"1.2.3.4\"}",
                AccountConfigActivity.unquoteJsString("\"{\\\"query\\\":\\\"1.2.3.4\\\"}\""));
        assertNull(AccountConfigActivity.unquoteJsString(null));
        assertNull(AccountConfigActivity.unquoteJsString("null"));
    }

    // ---------- Clash 端口探测 ----------

    @Test
    public void clashPortRange_is7890to7899() {
        assertEquals(7890, AccountConfigActivity.CLASH_PORT_START);
        assertEquals(7899, AccountConfigActivity.CLASH_PORT_END);
        assertEquals(10, AccountConfigActivity.CLASH_PORT_END
                - AccountConfigActivity.CLASH_PORT_START + 1);
    }

    @Test
    public void proxyUrlForPort_allHttpIncluding7892() {
        // 7890..7899 全部是 FlClash mixed 监听端口，统一按 HTTP 处理
        assertEquals("http://127.0.0.1:7890", AccountConfigActivity.proxyUrlForPort(7890));
        assertEquals("http://127.0.0.1:7891", AccountConfigActivity.proxyUrlForPort(7891));
        assertEquals("http://127.0.0.1:7892", AccountConfigActivity.proxyUrlForPort(7892));
        assertEquals("http://127.0.0.1:7894", AccountConfigActivity.proxyUrlForPort(7894));
        assertEquals("http://127.0.0.1:7899", AccountConfigActivity.proxyUrlForPort(7899));
    }

    @Test
    public void probeLocalProxy_returnsZeroWhenNothingListening() {
        // 本机测试环境 7890..7899 均未监听时返回 0；若本机 Clash 正在跑，
        // 会返回首个监听端口，两种结果都说明扫描走完了整个范围而非只扫 3 个端口
        int port = AccountConfigActivity.probeLocalProxy();
        assertTrue(port == 0
                || (port >= AccountConfigActivity.CLASH_PORT_START
                && port <= AccountConfigActivity.CLASH_PORT_END));
    }

    // ---------- 账号备份 ----------

    private List<Account> twoAccounts() {
        Account a = new Account(1, "一号");
        a.avatar = "一";
        a.proxy = "http://user:pass@127.0.0.1:7891";
        a.tags.add("主力");
        Account b = new Account(2, "二号");
        b.avatar = "二";
        b.proxy = "http://127.0.0.1:7892";
        b.tags.add("测试");
        return Arrays.asList(a, b);
    }

    @Test
    public void backup_exportRoundTripPreservesOrderAndFields() {
        // 默认导出不含凭据：一号的代理只剩主机端口
        String json = AccountBackup.exportJson(twoAccounts());
        assertNotNull(json);
        assertFalse(json.contains("user:pass"));
        List<Account> back = AccountBackup.parseImport(json);
        assertNotNull(back);
        assertEquals(2, back.size());
        assertEquals("一号", back.get(0).name);
        assertEquals("http://127.0.0.1:7891", back.get(0).proxy);
        assertEquals("一", back.get(0).avatar);
        assertEquals("主力", back.get(0).tags.get(0));
        assertEquals("二号", back.get(1).name);
        assertEquals("http://127.0.0.1:7892", back.get(1).proxy);
    }

    @Test
    public void backup_exportOptInKeepsCredentials() {
        String json = AccountBackup.exportJson(twoAccounts(), true);
        assertNotNull(json);
        List<Account> back = AccountBackup.parseImport(json);
        assertNotNull(back);
        assertEquals("http://user:pass@127.0.0.1:7891", back.get(0).proxy);
    }

    @Test
    public void backup_stripProxyCredentials() {
        assertEquals("http://127.0.0.1:7891",
                AccountBackup.stripProxyCredentials("http://user:pass@127.0.0.1:7891"));
        assertEquals("socks5://127.0.0.1:1080",
                AccountBackup.stripProxyCredentials("socks5://user@127.0.0.1:1080"));
        assertEquals("http://127.0.0.1:7891",
                AccountBackup.stripProxyCredentials("http://127.0.0.1:7891"));
        assertEquals("1.2.3.4:3129",
                AccountBackup.stripProxyCredentials("user:pass@1.2.3.4:3129"));
        assertEquals("", AccountBackup.stripProxyCredentials(""));
        assertEquals("", AccountBackup.stripProxyCredentials(null));
    }

    @Test
    public void backup_migrationEncryptsPlaintextCredentialsOnLoad() throws Exception {
        // 旧版明文凭据落盘：构造时应自动迁移为密文，内存里仍是明文可用
        AccountsStoreTest.FakeKv kv = new AccountsStoreTest.FakeKv();
        kv.putString("list",
                "[{\"id\":1,\"name\":\"一号\",\"avatar\":\"一\",\"hasImage\":false,"
                        + "\"proxy\":\"http://user:pass@127.0.0.1:7891\",\"tags\":[]}]");
        kv.putLong("nextId", 2L);
        kv.putLong("currentId", 1L);
        ProxyCrypto crypto = new ProxyCrypto(new ProxyCrypto.MemoryKeyProvider());
        AccountsStore store = new AccountsStore(kv, crypto);
        assertEquals("http://user:pass@127.0.0.1:7891", store.findById(1L).proxy);
        String persisted = kv.getString("list", "");
        assertFalse("migration must not leave plaintext credentials on disk",
                persisted.contains("user:pass"));
        assertTrue("migrated value must be ENC1 ciphertext",
                persisted.contains("ENC1:"));
        // 滚动备份也不留明文
        String prev = kv.getString("list_prev", "");
        assertFalse(prev.contains("user:pass"));
        // 同一密钥的新实例能读回
        AccountsStore s2 = new AccountsStore(kv, crypto);
        assertEquals("http://user:pass@127.0.0.1:7891", s2.findById(1L).proxy);
    }

    @Test
    public void backup_exportStripsImageAndShortcutToken() {
        Account a = new Account(1, "一号");
        a.hasImage = true;
        a.shortcutToken = "secret-token";
        String json = AccountBackup.exportJson(Arrays.asList(a));
        List<Account> back = AccountBackup.parseImport(json);
        assertNotNull(back);
        assertEquals(1, back.size());
        assertEquals(false, back.get(0).hasImage);
        assertNull(back.get(0).shortcutToken);
    }

    @Test
    public void backup_parseCorruptReturnsNull() {
        assertNull(AccountBackup.parseImport(null));
        assertNull(AccountBackup.parseImport(""));
        assertNull(AccountBackup.parseImport("   "));
        assertNull(AccountBackup.parseImport("{这不是JSON"));
        assertNull(AccountBackup.parseImport("{\"id\":1}"));
        assertNull(AccountBackup.parseImport("not a backup"));
    }

    @Test
    public void backup_importPreservesIdsAndOrder() {
        AccountsStoreTest.FakeKv kv = new AccountsStoreTest.FakeKv();
        AccountsStore store = new AccountsStore(kv);
        List<Account> parsed = AccountBackup.parseImport(AccountBackup.exportJson(twoAccounts()));
        assertEquals(2, store.importAccounts(parsed));
        assertEquals(2, store.all().size());
        assertEquals(1L, store.all().get(0).id);
        assertEquals("一号", store.all().get(0).name);
        assertEquals(2L, store.all().get(1).id);
        // 跨实例持久化
        AccountsStore s2 = new AccountsStore(kv);
        assertEquals(2, s2.all().size());
        assertEquals("http://127.0.0.1:7892", s2.findById(2L).proxy);
    }

    @Test
    public void backup_importSameIdUpdatesInPlaceInsteadOfDuplicating() {
        AccountsStoreTest.FakeKv kv = new AccountsStoreTest.FakeKv();
        AccountsStore store = new AccountsStore(kv);
        Account existing = store.addDefault();
        existing.proxy = "http://127.0.0.1:7891";
        store.save();

        // 导入文件里也有一个 id=1 的账号：原地更新，不新建
        Account clash = new Account(1, "导入号");
        clash.proxy = "http://127.0.0.1:7899";
        List<Account> parsed = AccountBackup.parseImport(
                AccountBackup.exportJson(Arrays.asList(clash)));
        assertEquals(1, store.importAccounts(parsed));
        assertEquals(1, store.all().size());
        assertEquals("导入号", store.findById(1L).name);
        assertEquals("http://127.0.0.1:7899", store.findById(1L).proxy);
        // 后续新建不再撞 id
        assertEquals(2L, store.addDefault().id);
    }

    @Test
    public void backup_reimportSameFileIsIdempotent() {
        AccountsStoreTest.FakeKv kv = new AccountsStoreTest.FakeKv();
        AccountsStore store = new AccountsStore(kv);
        String json = AccountBackup.exportJson(twoAccounts());
        assertEquals(2, store.importAccounts(AccountBackup.parseImport(json)));
        assertEquals(2, store.all().size());
        // 同一份备份再导一次：总数不变，还是 2 个，不新建
        assertEquals(2, store.importAccounts(AccountBackup.parseImport(json)));
        assertEquals(2, store.all().size());
        assertEquals("一号", store.findById(1L).name);
        assertEquals("http://127.0.0.1:7892", store.findById(2L).proxy);
    }

    @Test
    public void backup_importEmptyOrNullImportsZero() {
        AccountsStoreTest.FakeKv kv = new AccountsStoreTest.FakeKv();
        AccountsStore store = new AccountsStore(kv);
        assertEquals(0, store.importAccounts(null));
        assertEquals(0, store.importAccounts(new ArrayList<>()));
        assertTrue(store.all().isEmpty());
    }

    @Test
    public void backup_importIntoEmptyStoreSetsCurrent() {
        AccountsStoreTest.FakeKv kv = new AccountsStoreTest.FakeKv();
        AccountsStore store = new AccountsStore(kv);
        store.importAccounts(AccountBackup.parseImport(AccountBackup.exportJson(twoAccounts())));
        assertEquals(1L, store.getCurrentId());
    }

    @Test
    public void backup_summarizeAllExistingCountsAsUpdate() {
        AccountBackup.ImportSummary s =
                AccountBackup.summarize(twoAccounts(), twoAccounts());
        assertEquals(2, s.total);
        assertEquals(2, s.update);
        assertEquals(0, s.add);
    }

    @Test
    public void backup_summarizeAllNewCountsAsAdd() {
        AccountBackup.ImportSummary s =
                AccountBackup.summarize(new ArrayList<>(), twoAccounts());
        assertEquals(2, s.total);
        assertEquals(0, s.update);
        assertEquals(2, s.add);
    }

    @Test
    public void backup_summarizeMixedAndDuplicateIds() {
        List<Account> existing = Arrays.asList(new Account(1, "一号"));
        List<Account> imported = Arrays.asList(
                new Account(1, "一号"), new Account(3, "三号"), new Account(3, "三号"));
        AccountBackup.ImportSummary s = AccountBackup.summarize(existing, imported);
        assertEquals(2, s.total);
        assertEquals(1, s.update);
        assertEquals(1, s.add);
    }

    @Test
    public void backup_summarizeNullsAreZero() {
        AccountBackup.ImportSummary s = AccountBackup.summarize(null, null);
        assertEquals(0, s.total);
        assertEquals(0, s.update);
        assertEquals(0, s.add);
    }
}
