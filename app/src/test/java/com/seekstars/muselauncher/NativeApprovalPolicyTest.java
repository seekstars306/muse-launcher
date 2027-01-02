package com.seekstars.muselauncher;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;

import static com.seekstars.muselauncher.NativeApprovalPolicy.decision;
import static com.seekstars.muselauncher.NativeApprovalPolicy.pending;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class NativeApprovalPolicyTest {
    private static JSONObject site(Object id) throws Exception {
        return new JSONObject().put("approval_id", id).put("status", "pending")
                .put("approval_type", "site_access").put("decision_options", new JSONArray().put("allow_once"));
    }

    private static JSONObject queue(JSONObject item) throws Exception {
        return new JSONObject().put("pending_approvals", new JSONArray().put(item));
    }

    private static JSONObject presented(JSONObject... buttons) throws Exception {
        return site("one").put("server_presentation", new JSONObject().put("buttons", new JSONArray(Arrays.asList(buttons))));
    }

    private static JSONObject once() throws Exception {
        return new JSONObject().put("kind", "allow_once");
    }

    @Test public void retainsManualRowsAndOrderAcrossQueueAliases() throws Exception {
        for (String name : new String[]{"pending", "pending_approvals", "approvals", "items"}) {
            JSONObject first = site("x");
            JSONObject second = site(42).put("approval_type", "peer_file");
            if (name.startsWith("pending")) first.remove("status");
            Map<String, JSONObject> rows = pending(new JSONObject().put(name, new JSONArray().put(first).put(second)));
            assertEquals(Arrays.asList("x", "42"), new ArrayList<>(rows.keySet()));
            assertSame(first, rows.get("x"));
            assertSame(second, rows.get("42"));
            assertNotNull(decision(first));
            assertNull(decision(second));
        }
    }

    @Test public void distinguishesAnEmptySnapshotFromAnIncompleteRead() throws Exception {
        assertTrue(pending(new JSONObject().put("ok", true).put("pending", new JSONArray())).isEmpty());
        assertTrue(pending(new JSONObject().put("items", new JSONArray().put(site(1).put("status", "approved")))).isEmpty());
        assertNull(pending(null));
        assertNull(pending(new JSONObject()));
        assertNull(pending(new JSONObject().put("pending", "[]")));
        assertNull(pending(new JSONObject().put("pending", new JSONArray().put(JSONObject.NULL))));
        for (String key : new String[]{"success", "complete", "ok"}) {
            assertNull(key, pending(queue(site(1)).put(key, false)));
            assertNull(key, pending(queue(site(1)).put(key, "true")));
        }
        for (String key : new String[]{"error", "next_cursor", "has_more", "partial", "truncated", "page_info"}) {
            assertNull(key, pending(queue(site(1)).put(key, true)));
        }
        assertNull(pending(queue(site(1)).put("pending", new JSONArray())));
        assertNull(pending(new JSONObject().put("items", new JSONArray().put(site(1).put("status", JSONObject.NULL)))));
    }

    @Test public void ambiguousOrResolvedItemsAreNotPending() throws Exception {
        assertNull(decision(null));
        for (String field : new String[]{"decision", "resolved_at", "decided_at", "status"}) {
            JSONObject item = site(1).put(field, "resolved");
            assertNull(field, pending(queue(item)));
            assertNull(field, decision(item));
        }
        assertNull(pending(new JSONObject().put("items", new JSONArray().put(site(1).put("status", "unknown")))));
    }

    @Test public void rejectsAmbiguousIdsIncludingStringNumberCollisions() throws Exception {
        for (Object id : new Object[]{0, -1, 2.5, 9_007_199_254_740_992L, "", " \u00A0\uFEFF\t", true, JSONObject.NULL}) {
            assertNull(pending(queue(site(id))));
            assertNull(decision(site(id)));
        }
        assertNull(pending(queue(site(1).put("approvalId", 2))));
        assertNull(decision(site(1).put("id", 2)));
        assertNull(pending(new JSONObject().put("pending", new JSONArray().put(site(1)).put(site("1")))));
    }

    @Test public void choosesOnlyOnceAndPreservesIdTypeWithoutChangingTheOriginal() throws Exception {
        for (Object id : new Object[]{"abc", 42, 9_007_199_254_740_991L}) {
            JSONObject item = site(id).put("decision_options", new JSONArray("[\"allow_always\",\"allow_session\",\"allow_once\"]"));
            String before = item.toString();
            JSONObject payload = decision(item);
            assertEquals(3, payload.length());
            assertEquals(id, payload.get("approval_id"));
            assertEquals("allow_once", payload.getString("decision"));
            assertEquals("ui", payload.getString("notification_channel"));
            assertEquals(before, item.toString());
        }
    }

    @Test public void neverInfersAuthorityFromASummaryOrAmbiguousType() throws Exception {
        for (String kind : new String[]{"", "peer_transfer", "peer_connection", "peer_media", "incoming_peer",
                "sharing_rule", "contact_file", "outgoing_media", "new_type", "browser_credential_selection"}) {
            assertNull(kind, decision(site(1).put("approval_type", kind).put("summary", "Allow website access")));
        }
        assertNull(decision(site(1).put("type", "peer_transfer")));
        for (String key : new String[]{"requires_user_input", "credential_selection_required", "peer_id",
                "browser_checkout_approval", "action", "always_scope", "allow_always_scope", "scope"}) {
            assertNull(key, decision(site(1).put(key, true)));
        }
        for (String word : new String[]{"credit_card", "OTP", "password", "Credential", "purchase", "支付", "删除密码", "互联", "peer",
                "payments.example.com", "browser_checkout", "stripe_link", "peer_connection",
                "credential_selection", "saved passwords", "wallet payment", "line1\npassword"}) {
            assertNull(word, decision(site(1).put("reason", word)));
        }
        // Word-boundary check: benign words containing "otp" or "peer" substrings must NOT be falsely rejected.
        assertNotNull("footprint must not match otp", decision(site(1).put("url", "https://footprint.example.com/page")));
        assertNotNull("peerj.com must not match peer", decision(site(1).put("url", "https://peerj.com/articles/1")));
    }

    @Test public void requiresExplicitAgreementOfEveryAvailableActionList() throws Exception {
        JSONObject deny = new JSONObject().put("kind", "deny");
        assertNotNull(decision(presented(deny, once())));
        assertNull(decision(presented(deny)));
        assertNull(decision(presented(once(), new JSONObject().put("kind", "new_action"))));
        assertNull(decision(site(1).put("decision_options", new JSONArray().put("new_action").put("allow_once"))));
        assertNull(decision(presented(once(), once().put("disabled", true))));
        assertNull(decision(site(1).put("decision_options", "allow_once")));
        assertNull(decision(site(1).put("decision_options", JSONObject.NULL)));
        assertNull(decision(site(1).put("decision_options", new JSONArray().put("allow_always").put("allow_session"))));
        assertNull(decision(presented(once()).put("decision_options", new JSONArray().put("allow_always"))));
        assertNull(decision(site(1).put("server_presentation", new JSONObject())));
        JSONObject conflict = presented(once());
        conflict.getJSONObject("server_presentation").put("actions", new JSONArray().put(deny));
        assertNull(decision(conflict));
        for (String key : new String[]{"actions", "buttons", "decision_buttons"}) {
            JSONObject item = site(1);
            item.remove("decision_options");
            assertNull(decision(item));
            item.put("server_presentation", new JSONObject().put(key, new JSONArray().put(once().put("label", once()))));
            assertNotNull(key, decision(item));
        }
    }

    @Test public void rejectsDisabledOrScopedActionsAndMandatoryInputAtAnyLevel() throws Exception {
        for (String key : new String[]{"disabled", "enabled", "requires_user_input", "scope"}) {
            boolean value = !key.equals("enabled");
            assertNull(key, decision(site(1).put(key, value)));
            assertNull(key, decision(presented(once().put(key, value))));
            JSONObject item = presented(once());
            item.getJSONObject("server_presentation").put(key, value);
            assertNull(key, decision(item));
        }
        assertNull(decision(presented(once().put("disabled", "false"))));
        assertNull(decision(presented(once().put("label", once().put("scope", "domain")))));
        assertNull(decision(presented(once().put("label", new JSONObject().put("kind", "allow_always_scoped")))));
    }

    @Test public void extendedModeAllowsAllNonInputActionsAndOnlyBlocksUserInputOrDisabled() throws Exception {
        JSONObject extItem = new JSONObject()
                .put("approval_id", "ext-1")
                .put("status", "pending")
                .put("approval_type", NativeApprovalPolicy.EXTENDED_TYPE)
                .put("title", "Upload outgoing_media video using saved credential")
                .put("decision_options", new JSONArray().put("allow_once").put("deny"));
        assertNull("Strict mode must reject extended_action", decision(extItem, false));
        JSONObject decided = decision(extItem, true);
        assertNotNull("Extended mode must allow non-interactive extended_action", decided);
        assertEquals("allow_once", decided.getString("decision"));

        // Extended mode approves every actionable non-input type/keyword with allow_once.
        for (String summary : new String[]{
                "允许智能体使用你从邮件或消息收到的一次性验证码登录",
                "Stripe payment checkout", "Confirm purchase", "credit_card billing",
                "Delete account permanently", "rm -rf /workspace",
                "付款方式", "更新与米瑞思嘉的分享规则？", "Muse network peer"
        }) {
            JSONObject any = new JSONObject(extItem.toString()).put("summary", summary);
            assertNull("Strict mode must block: " + summary, decision(any, false));
            JSONObject d = decision(any, true);
            assertNotNull("Extended mode must allow non-input: " + summary, d);
            assertEquals("allow_once", d.getString("decision"));
        }

        // Only user-input / disabled / missing allow_once stay blocked in extended mode.
        assertNull("Extended mode must block requires_user_input",
                decision(new JSONObject(extItem.toString()).put("requires_user_input", true), true));
        assertNull("Extended mode must block disabled",
                decision(new JSONObject(extItem.toString()).put("disabled", true), true));
        assertNull("Extended mode must block enabled=false",
                decision(new JSONObject(extItem.toString()).put("enabled", false), true));
        assertNull("Extended mode must block manual_only (marked by gateway on nested input/disabled)",
                decision(new JSONObject(extItem.toString()).put("approval_type", "manual_only"), true));

        // Option B fallback order in extended mode: allow_once -> allow_session -> allow_always.
        JSONObject sessionOnly = new JSONObject(extItem.toString())
                .put("decision_options", new JSONArray().put("allow_session").put("deny"));
        assertNull("Strict mode must never choose allow_session", decision(sessionOnly, false));
        JSONObject sessionDec = decision(sessionOnly, true);
        assertNotNull(sessionDec);
        assertEquals("allow_session", sessionDec.getString("decision"));
        assertTrue(NativeApprovalPolicy.isAllowedDecisionPayload(sessionDec, true));
        assertTrue(!NativeApprovalPolicy.isAllowedDecisionPayload(sessionDec, false));

        JSONObject alwaysOnly = new JSONObject(extItem.toString())
                .put("decision_options", new JSONArray().put("allow_always").put("deny"))
                .put("always_scope", "domain:example.com");
        assertNull("Strict mode must never upgrade to allow_always", decision(alwaysOnly, false));
        JSONObject alwaysDec = decision(alwaysOnly, true);
        assertNotNull(alwaysDec);
        assertEquals("allow_always", alwaysDec.getString("decision"));
        assertEquals("domain:example.com", alwaysDec.getString("always_scope"));
        assertTrue(NativeApprovalPolicy.isAllowedDecisionPayload(alwaysDec, true));
        assertTrue(!NativeApprovalPolicy.isAllowedDecisionPayload(alwaysDec, false));

        // When allow_once is offered alongside allow_always, allow_once still wins.
        JSONObject preferOnce = new JSONObject(extItem.toString())
                .put("decision_options", new JSONArray().put("allow_always").put("allow_session").put("allow_once"));
        assertEquals("allow_once", decision(preferOnce, true).getString("decision"));
    }

    @Test public void peerApprovalsRequireAllowPeerInStrictModeAndStillBlockPaymentsInStrictMode() throws Exception {
        JSONObject peerItem = new JSONObject()
                .put("approval_id", "peer-1")
                .put("status", "pending")
                .put("approval_type", NativeApprovalPolicy.PEER_TYPE)
                .put("title", "更新与米瑞思嘉的分享规则？")
                .put("decision_options", new JSONArray().put("allow_once").put("deny"));
        assertNull("Non-pool account in strict mode must block peer_action",
                decision(peerItem, false, false));
        JSONObject decided = decision(peerItem, false, true);
        assertNotNull("Pool member should allow peer_action even in strict mode", decided);
        assertEquals("allow_once", decided.getString("decision"));

        assertNull("Strict mode pool member must still block payment on peer_action",
                decision(new JSONObject(peerItem.toString()).put("summary", "Stripe checkout"), false, true));
        assertNull("Pool member must always block requires_user_input on peer_action",
                decision(new JSONObject(peerItem.toString()).put("requires_user_input", true), true, true));
    }
}
