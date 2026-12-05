package com.seekstars.muselauncher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** P1-1：ProxyCrypto AES/GCM 加密/解密（内存密钥提供者，纯 JVM 测试） */
public class ProxyCryptoTest {

    @Test
    public void roundTripPreservesCredentials() throws Exception {
        ProxyCrypto crypto = new ProxyCrypto(new ProxyCrypto.MemoryKeyProvider());
        String enc = crypto.encrypt("http://user:pass@127.0.0.1:7891");
        assertTrue(ProxyCrypto.isEncrypted(enc));
        assertFalse(enc.contains("user:pass"));
        assertEquals("http://user:pass@127.0.0.1:7891", crypto.decrypt(enc));
    }

    @Test
    public void differentIvEachTime() throws Exception {
        ProxyCrypto crypto = new ProxyCrypto(new ProxyCrypto.MemoryKeyProvider());
        String a = crypto.encrypt("http://u:p@1.2.3.4:3129");
        String b = crypto.encrypt("http://u:p@1.2.3.4:3129");
        assertFalse(a.equals(b));
        assertEquals("http://u:p@1.2.3.4:3129", crypto.decrypt(a));
        assertEquals("http://u:p@1.2.3.4:3129", crypto.decrypt(b));
    }

    @Test
    public void emptyAndPlainValuesAreNotEncrypted() throws Exception {
        // ProxyCrypto 只负责 ENC1: 密文；无账密代理的明文直通是 AccountsStore
        // toPersistedProxy 的职责（见 addDefault_inheritsProxy），这里只验证
        // Crypto 本身的边界：空值/明文不产生密文，decrypt 只认 ENC1: 前缀
        ProxyCrypto crypto = new ProxyCrypto(new ProxyCrypto.MemoryKeyProvider());
        assertNull(crypto.encrypt(null));
        assertNull(crypto.encrypt(""));
        assertNull(crypto.decrypt(null));
        assertNull(crypto.decrypt(""));
        assertNull(crypto.decrypt("http://127.0.0.1:7891"));
        assertFalse(ProxyCrypto.isEncrypted("http://127.0.0.1:7891"));
        assertFalse(ProxyCrypto.isEncrypted(""));
        assertFalse(ProxyCrypto.isEncrypted(null));
    }

    @Test
    public void tamperedCiphertextFailsToDecrypt() throws Exception {
        ProxyCrypto crypto = new ProxyCrypto(new ProxyCrypto.MemoryKeyProvider());
        String enc = crypto.encrypt("http://user:pass@127.0.0.1:7891");
        // 改一位密文：GCM tag 校验应失败，返回 null
        String tampered = enc.substring(0, enc.length() - 2) + "AA";
        assertNull(crypto.decrypt(tampered));
        assertNull(crypto.decrypt("ENC1:not-base64!!!"));
        assertNull(crypto.decrypt("ENC1:"));
    }

    @Test
    public void hasCredentialsDetection() {
        assertTrue(ProxyCrypto.hasCredentials("http://user:pass@1.2.3.4:3129"));
        assertTrue(ProxyCrypto.hasCredentials("socks5://user@127.0.0.1:1080"));
        assertFalse(ProxyCrypto.hasCredentials("http://127.0.0.1:7891"));
        assertFalse(ProxyCrypto.hasCredentials(""));
        assertFalse(ProxyCrypto.hasCredentials(null));
    }

    @Test
    public void decryptFailureLeavesAccountUsable() throws Exception {
        // 密钥丢了（换机/清数据）时旧密文解不开：decrypt 返回 null，调用方清空代理
        // 但不能崩溃；这里验证 API 行为
        ProxyCrypto crypto = new ProxyCrypto(new ProxyCrypto.MemoryKeyProvider());
        assertNull(crypto.decrypt("ENC1:aGVsbG8gd29ybGQ="));
    }
}
