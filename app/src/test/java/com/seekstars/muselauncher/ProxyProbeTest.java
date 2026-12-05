package com.seekstars.muselauncher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;

/** P1-2：ProxyProbe 协议判定（HTTP 响应解析、SOCKS5 握手、假服务器实测） */
public class ProxyProbeTest {

    @Test
    public void httpResponseParser() {
        assertTrue(ProxyProbe.isHttpResponse(
                "HTTP/1.1 200 OK\r\nContent-Length: 0\r\n\r\n".getBytes()));
        assertTrue(ProxyProbe.isHttpResponse("HTTP/1.0 400 Bad Request\r\n".getBytes()));
        assertFalse(ProxyProbe.isHttpResponse(new byte[]{0x05, 0x00}));
        assertFalse(ProxyProbe.isHttpResponse(new byte[0]));
        assertFalse(ProxyProbe.isHttpResponse(null));
    }

    @Test
    public void socks5ReplyParser() {
        // 只有 05 00（无认证通过）才算可用；05 FF 是“无可用认证方法”，不可用
        assertTrue(ProxyProbe.isSocks5Reply(new byte[]{0x05, 0x00}));
        assertFalse(ProxyProbe.isSocks5Reply(new byte[]{0x05, (byte) 0xFF}));
        assertFalse(ProxyProbe.isSocks5Reply(new byte[]{0x05}));
        assertFalse(ProxyProbe.isSocks5Reply(new byte[]{0x04, 0x00}));
        assertFalse(ProxyProbe.isSocks5Reply(new byte[0]));
    }

    @Test
    public void proxyUrlForProtocol() {
        assertEquals("http://127.0.0.1:7890",
                ProxyProbe.proxyUrlFor(7890, ProxyProbe.PROTOCOL_HTTP));
        assertEquals("socks5://127.0.0.1:7892",
                ProxyProbe.proxyUrlFor(7892, ProxyProbe.PROTOCOL_SOCKS5));
        assertEquals("http://127.0.0.1:7899",
                ProxyProbe.proxyUrlFor(7899, null));
    }

    @Test
    public void protocolLabel() {
        assertEquals("HTTP", ProxyProbe.protocolLabel("http://127.0.0.1:7890"));
        assertEquals("SOCKS5", ProxyProbe.protocolLabel("socks5://127.0.0.1:1080"));
        assertEquals("SOCKS5", ProxyProbe.protocolLabel("socks://127.0.0.1:1080"));
        assertEquals("SOCKS4", ProxyProbe.protocolLabel("socks4://127.0.0.1:1080"));
        assertEquals("HTTPS", ProxyProbe.protocolLabel("https://1.2.3.4:3129"));
        assertEquals("HTTP", ProxyProbe.protocolLabel("127.0.0.1:7890"));
        assertEquals("HTTP", ProxyProbe.protocolLabel(""));
    }

    @Test
    public void detectProtocolHttpServer() throws Exception {
        // 假 HTTP 监听：读到 GET 即回 HTTP/1.1 400
        try (ServerSocket server = new ServerSocket(0)) {
            int port = server.getLocalPort();
            Thread t = new Thread(() -> {
                try (Socket s = server.accept()) {
                    InputStream in = s.getInputStream();
                    byte[] buf = new byte[256];
                    in.read(buf);
                    OutputStream out = s.getOutputStream();
                    out.write("HTTP/1.1 400 Bad Request\r\nContent-Length: 0\r\n\r\n"
                            .getBytes("UTF-8"));
                    out.flush();
                } catch (Exception ignored) {
                }
            });
            t.setDaemon(true);
            t.start();
            assertEquals(ProxyProbe.PROTOCOL_HTTP, ProxyProbe.detectProtocol("127.0.0.1", port));
        }
    }

    @Test
    public void detectProtocolSocks5Server() throws Exception {
        // 假 SOCKS5 监听：循环 accept；先收到的 HTTP 探测直接静默断开，
        // 收到 0x05 开头的 SOCKS5 握手才回 05 00（和真 SOCKS5 服务行为一致）
        try (ServerSocket server = new ServerSocket(0)) {
            int port = server.getLocalPort();
            Thread t = new Thread(() -> {
                try {
                    while (!server.isClosed()) {
                        Socket s = server.accept();
                        try {
                            InputStream in = s.getInputStream();
                            int first = in.read();
                            if (first == 0x05) {
                                OutputStream out = s.getOutputStream();
                                out.write(new byte[]{0x05, 0x00});
                                out.flush();
                            }
                        } finally {
                            s.close();
                        }
                    }
                } catch (Exception ignored) {
                }
            });
            t.setDaemon(true);
            t.start();
            assertEquals(ProxyProbe.PROTOCOL_SOCKS5,
                    ProxyProbe.detectProtocol("127.0.0.1", port));
        }
    }

    @Test
    public void detectProtocolClosedPortReturnsNull() {
        int port;
        try (ServerSocket s = new ServerSocket(0)) {
            port = s.getLocalPort();
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        assertNull(ProxyProbe.detectProtocol("127.0.0.1", port));
    }

    @Test
    public void probeRangePicksFirstLivePort() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            int port = server.getLocalPort();
            Thread t = new Thread(() -> {
                try {
                    while (!server.isClosed()) {
                        Socket s = server.accept();
                        InputStream in = s.getInputStream();
                        byte[] buf = new byte[256];
                        in.read(buf);
                        OutputStream out = s.getOutputStream();
                        out.write("HTTP/1.1 400 Bad Request\r\n\r\n".getBytes("UTF-8"));
                        out.flush();
                        s.close();
                    }
                } catch (Exception ignored) {
                }
            });
            t.setDaemon(true);
            t.start();
            ProxyProbe.Result r = ProxyProbe.probeRange(port, port);
            assertNotNull(r);
            assertEquals(port, r.port);
            assertEquals(ProxyProbe.PROTOCOL_HTTP, r.protocol);
            assertEquals("http://127.0.0.1:" + port, r.proxyUrl());
        }
    }
}
