package com.seekstars.muselauncher;

import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class WebRtcPolicyTest {
    @Test public void blankFramesAreProtectedImmediatelyAndAfterLoad() throws Exception {
        String html = """
                <body><script>
                const available = w => typeof w.RTCPeerConnection === 'function'
                    || typeof w.webkitRTCPeerConnection === 'function';
                const blank = document.createElement('iframe');
                let atLoad;
                blank.onload = () => { atLoad = available(frames[0]); };
                const inserted = document.body.appendChild(blank);
                const indexed = available(frames[0]);
                const child = blank.contentWindow;
                const byDocument = blank.contentDocument.defaultView;
                const nested = child.document.createElement('iframe');
                child.document.body.append(nested);
                const inline = document.createElement('iframe');
                inline.srcdoc = '<p>ok</p>';
                document.body.append(inline);
                const initialInline = available(frames[1]);
                const ordinaryDom = inserted === blank && child === byDocument
                    && child.document.body.firstChild === nested;
                setTimeout(() => {
                  document.title = JSON.stringify([ordinaryDom, atLoad, indexed, available(child),
                      available(byDocument), available(nested.contentWindow), initialInline]);
                }, 50);
                </script>
                """;
        assertEquals("[true,false,false,false,false,false,false]", checkPage(true, html));
        assertEquals("[true,true,true,true,true,true,true]", checkPage(false, html));
    }

    @Test public void parserFramesStayProtectedAcrossDocumentRewrites() throws Exception {
        String html = """
                <body><script>
                window.onload = () => setTimeout(() => {
                  function available() {
                    const child = frames[0];
                    return typeof child.RTCPeerConnection === 'function'
                        || typeof child.webkitRTCPeerConnection === 'function';
                  }
                  const results = {};
                  window.recordLoad = key => { results[key] = available(); };
                  const opened = document.open();
                  results.sameDocument = opened === document;
                  document.write(`<iframe onload="recordLoad('explicitLoad')"></iframe>`);
                  results.explicitRead = available();
                  document.close();
                  // 第二次由 writeln 隐式重写，帧数不变，但窗口已更换。
                  const first = frames[0];
                  document.writeln(`<iframe onload="recordLoad('implicitLoad')"></iframe>`);
                  results.replaced = frames.length === 1 && frames[0] !== first;
                  results.implicitRead = available();
                  document.close();
                  let conversions = 0;
                  const wrapped = new String(`<iframe onload="recordLoad('wrappedLoad')"></iframe>`);
                  wrapped.toString = function() { conversions++; return this.valueOf(); };
                  document.write(wrapped);
                  results.conversions = conversions;
                  results.wrappedRead = available();
                  document.close();
                  document.title = JSON.stringify([results]);
                }, 0);
                </script>
                """;
        for (boolean blocked : new boolean[]{true, false}) {
            JSONObject results = new JSONArray(checkPage(blocked, html)).getJSONObject(0);
            assertTrue(results.getBoolean("sameDocument"));
            assertTrue(results.getBoolean("replaced"));
            assertEquals(1, results.getInt("conversions"));
            for (String key : new String[]{"explicitLoad", "explicitRead", "implicitLoad", "implicitRead",
                    "wrappedLoad", "wrappedRead"}) {
                assertEquals(key, !blocked, results.getBoolean(key));
            }
        }
    }

    @Test public void rangeInsertionAndSameCountReplacementAreProtectedImmediately() throws Exception {
        String html = """
                <body><script>
                function frame() {
                  const element = document.createElement('iframe');
                  element.srcdoc = '<p>child</p>';
                  return element;
                }
                function available() {
                  if (frames.length !== 1) throw new Error('expected one frame');
                  return typeof frames[0].RTCPeerConnection === 'function'
                      || typeof frames[0].webkitRTCPeerConnection === 'function';
                }
                const range = document.createRange();
                range.selectNodeContents(document.body);
                range.collapse(false);
                const first = frame();
                range.insertNode(first);
                const inserted = available();
                const previous = frames[0];
                const second = frame();
                document.body.replaceChild(second, first);
                const replaced = available();
                const changed = previous !== frames[0];
                second.replaceWith(frame());
                const replacedAgain = available();
                document.title = JSON.stringify([{inserted, replaced, changed, replacedAgain}]);
                </script>
                """;
        for (boolean blocked : new boolean[]{true, false}) {
            JSONObject results = new JSONArray(checkPage(blocked, html)).getJSONObject(0);
            assertTrue(results.getBoolean("changed"));
            for (String key : new String[]{"inserted", "replaced", "replacedAgain"}) {
                assertEquals(key, !blocked, results.getBoolean(key));
            }
        }
    }

    @Test public void initialMarkupAndCrossDocumentInsertionsAreProtected() throws Exception {
        String html = """
                <body><iframe srcdoc="<p>initial</p>"></iframe><script>
                function available(child) {
                  return typeof child.RTCPeerConnection === 'function'
                      || typeof child.webkitRTCPeerConnection === 'function';
                }
                const markup = available(frames[0]);
                const child = frames[0].document;
                const host = document.createElement('div');
                child.body.appendChild(host);
                const nested = document.createElement('iframe');
                nested.srcdoc = '<p>nested</p>';
                host.appendChild(nested);
                const adopted = available(frames[0][0]);
                const other = document.createElement('iframe');
                other.srcdoc = '<p>other</p>';
                Node.prototype.appendChild.call(child.body, other);
                const borrowed = available(frames[0][1]);
                document.title = JSON.stringify([{markup, adopted, borrowed}]);
                </script>
                """;
        for (boolean blocked : new boolean[]{true, false}) {
            JSONObject results = new JSONArray(checkPage(blocked, html)).getJSONObject(0);
            for (String key : new String[]{"markup", "adopted", "borrowed"}) {
                assertEquals(key, !blocked, results.getBoolean(key));
            }
        }
    }

    @Test public void protectionPrecedesCustomElementConnection() throws Exception {
        String html = """
                <body><script>
                const results = {calls: 0};
                class ConnectionCheck extends HTMLElement {
                  connectedCallback() {
                    results.calls++;
                    results.receiver = this === element;
                    results.available = typeof frames[0].RTCPeerConnection === 'function'
                        || typeof frames[0].webkitRTCPeerConnection === 'function';
                  }
                }
                const callback = ConnectionCheck.prototype.connectedCallback;
                customElements.define('connection-check', ConnectionCheck);
                results.unchanged = callback === ConnectionCheck.prototype.connectedCallback;
                results.registered = customElements.get('connection-check') === ConnectionCheck;
                const element = document.createElement('connection-check');
                const container = document.createElement('div');
                const frame = document.createElement('iframe');
                frame.srcdoc = '<p>content</p>';
                container.append(frame, element);
                document.body.appendChild(container);
                document.title = JSON.stringify([results]);
                </script>
                """;
        for (boolean blocked : new boolean[]{true, false}) {
            JSONObject results = new JSONArray(checkPage(blocked, html)).getJSONObject(0);
            assertEquals(1, results.getInt("calls"));
            assertTrue(results.getBoolean("receiver"));
            assertTrue(results.getBoolean("unchanged"));
            assertTrue(results.getBoolean("registered"));
            assertEquals(!blocked, results.getBoolean("available"));
        }
    }

    @Test public void appliesBeforeFirstScriptInPageAndCrossOriginFrame() throws Exception {
        String main = "<script>const rtc=typeof RTCPeerConnection==='function'||"
                + "typeof webkitRTCPeerConnection==='function';"
                + "onmessage=e=>document.title=JSON.stringify([rtc,e.data]);</script>"
                + "<iframe src='https://child.invalid/'></iframe>";
        assertEquals("[false,false]", checkPage(true, main));
        assertEquals("[true,true]", checkPage(false, main));
    }

    private String checkPage(boolean blocked, String main) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<String> result = new AtomicReference<>();
        WebView page = AndroidTestSupport.onMain(() -> {
            WebView view = new WebView(AndroidTestSupport.targetContext());
            view.getSettings().setJavaScriptEnabled(true);
            assertTrue(WebRtcPolicy.install(view, blocked));
            view.setWebViewClient(new WebViewClient() {
                @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest req) {
                    String probe = "<script>const rtc=typeof RTCPeerConnection==='function'||"
                            + "typeof webkitRTCPeerConnection==='function';";
                    String html = req.isForMainFrame() ? main : probe + "parent.postMessage(rtc,'*');</script>";
                    return new WebResourceResponse("text/html", "UTF-8",
                            new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)));
                }

            });
            view.setWebChromeClient(new WebChromeClient() {
                @Override public void onReceivedTitle(WebView v, String title) {
                    if (title != null && title.startsWith("[")) {
                        result.set(title);
                        done.countDown();
                    }
                }
            });
            view.loadUrl("https://page.invalid/");
            return view;
        });
        try {
            assertTrue(done.await(10, TimeUnit.SECONDS));
            return result.get();
        } finally {
            AndroidTestSupport.onMain(() -> { page.destroy(); return null; });
        }
    }
}
