package cn.tolim.brainid.oapi.sdk.auth;

import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.crypto.Crypto;
import cn.tolim.brainid.oapi.sdk.crypto.XmlSecurity;
import cn.tolim.brainid.oapi.sdk.error.InvalidRequest;
import cn.tolim.brainid.oapi.sdk.error.InvalidToken;
import cn.tolim.brainid.oapi.sdk.model.AccessToken;
import cn.tolim.brainid.oapi.sdk.model.LogoutOutcome;
import cn.tolim.brainid.oapi.sdk.model.PendingLogin;
import cn.tolim.brainid.oapi.sdk.model.Session;
import cn.tolim.brainid.oapi.sdk.store.InMemorySessionStore;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MockResponse;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MutableClock;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.TestServer;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HardeningTest {
    private static String deepXml(int depth) {
        return "<r>" + "<a>".repeat(depth) + "</a>".repeat(depth) + "</r>";
    }

    private static String wideXml(int count) {
        return "<r>" + "<a/>".repeat(count) + "</r>";
    }

    private static String encode(String xml) {
        return Base64.getEncoder().encodeToString(xml.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void xmlParserRejectsDoctypeDeepAndWideDocuments() {
        for (String payload : List.of(
                "<!DOCTYPE r [<!ENTITY x \"y\">]><r>&x;</r>",
                "<!doctype r SYSTEM \"http://evil.example/x.dtd\"><r/>",
                deepXml(XmlSecurity.MAX_XML_DEPTH + 10),
                wideXml(XmlSecurity.MAX_XML_NODES + 1))) {
            assertThrows(XmlSecurity.XmlException.class, () -> XmlSecurity.parseXml(payload),
                    payload.substring(0, Math.min(40, payload.length())));
        }
    }

    @Test
    void samlAndCasRejectHostileXml() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(TestSupport.SAML_FIXTURE_ISSUE_NOW + 60);
            Config samlConfig = TestSupport.samlFixtureConfigBuilder(server).build();
            Auth samlAuth = TestSupport.auth(samlConfig, clock);
            for (String xml : List.of(
                    deepXml(200),
                    wideXml(25000),
                    "<!DOCTYPE saml2p:Response [<!ENTITY x \"y\">]><r>&x;</r>")) {
                assertThrows(InvalidToken.class,
                        () -> samlAuth.handleCallback(Map.of("SAMLResponse", encode(xml)), null));
            }

            String[] casBody = {"<not-xml"};
            server.route("/connect/" + TestSupport.APP_CODE + "/cas/p3/serviceValidate",
                    req -> MockResponse.text(200, casBody[0], "application/xml"));
            Config casConfig = TestSupport.configBuilder(server).protocol("cas").build();
            Auth casAuth = TestSupport.auth(casConfig, clock);
            for (String xml : List.of(
                    deepXml(200),
                    wideXml(25000),
                    "<!DOCTYPE serviceResponse [<!ENTITY x \"y\">]><serviceResponse>&x;</serviceResponse>")) {
                casBody[0] = xml;
                String state = casAuth.startLogin().getState();
                assertThrows(InvalidToken.class,
                        () -> casAuth.handleCallback(Map.of("ticket", "ST-xml"), state));
            }
            assertNull(casAuth.getSessionStore().findById("none"));
        }
    }

    private static Map<String, Object> logoutClaims(Config config, String jti, long now) {
        Map<String, Object> claims = TestSupport.logoutClaims(jti, now);
        claims.put("iss", config.getIssuer());
        claims.put("aud", List.of(TestSupport.CLIENT_ID));
        return claims;
    }

    @Test
    void logoutFallsBackToSubjectAndMatchesIdentityAliases() throws Exception {
        try (TestServer server = new TestServer()) {
            KeyPair keyPair = TestSupport.rsaKeyPair();
            server.route("/connect/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", keyPair.getPublic())));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            auth.getSessionStore().save(TestSupport.newSession(
                    "s1", "user-1", "sid-local-1", "id-1", clock.getSeconds()));
            auth.getSessionStore().save(TestSupport.newSession(
                    "s2", "user-2", "sid-local-2", "id-2", clock.getSeconds()));

            // sid from a non-SAML protocol never matches the local session sid: fall back to sub.
            Map<String, Object> fallbackClaims = logoutClaims(config, "jti-fallback", clock.getSeconds());
            fallbackClaims.put("sid", "sid-central-unmatched");
            String fallbackToken = TestSupport.logoutToken(keyPair.getPrivate(), "k1", fallbackClaims);
            var outcome = auth.processLogoutToken(fallbackToken);
            assertEquals(1, outcome.getDeletedSessions());
            assertNull(auth.getSessionStore().findById("s1"));
            assertNotNull(auth.getSessionStore().findById("s2"));
            assertTrue(auth.getRevocationStore().revokedSid("sid-central-unmatched"));
            assertTrue(auth.getRevocationStore().revokedSubject("user-1"));

            // Matching sid revokes the sid but not the subject.
            auth.getSessionStore().save(TestSupport.newSession(
                    "s3", "user-3", "sid-match", "id-3", clock.getSeconds()));
            Map<String, Object> matchClaims = logoutClaims(config, "jti-match", clock.getSeconds());
            matchClaims.put("sub", "user-3");
            matchClaims.put("sid", "sid-match");
            var matchOutcome = auth.processLogoutToken(
                    TestSupport.logoutToken(keyPair.getPrivate(), "k1", matchClaims));
            assertEquals(1, matchOutcome.getDeletedSessions());
            assertTrue(auth.getRevocationStore().revokedSid("sid-match"));
            assertFalse(auth.getRevocationStore().revokedSubject("user-3"));

            // Subject matches identity aliases from protocol claims (CAS/Form userId).
            Map<String, Object> aliasClaimsMap = new LinkedHashMap<>();
            aliasClaimsMap.put("sub", "alice");
            aliasClaimsMap.put("userId", "u-123");
            aliasClaimsMap.put("username", "alice");
            Session aliasSession = new Session("alias-1", "alice", null, "", "", null,
                    aliasClaimsMap, clock.getSeconds(), clock.getSeconds(), clock.getSeconds() + 3600);
            auth.getSessionStore().save(aliasSession);
            Map<String, Object> aliasLogout = logoutClaims(config, "jti-alias", clock.getSeconds());
            aliasLogout.put("sub", "u-123");
            aliasLogout.remove("sid");
            var aliasOutcome = auth.processLogoutToken(
                    TestSupport.logoutToken(keyPair.getPrivate(), "k1", aliasLogout));
            assertEquals(1, aliasOutcome.getDeletedSessions());
            assertNull(auth.getSessionStore().findById("alias-1"));
            assertTrue(auth.getRevocationStore().revokedSubject("u-123"));

            // A fresh session carrying the revoked alias is rejected on authentication.
            auth.getSessionStore().save(new Session("alias-2", "bob", null, "", "", null,
                    Map.of("userId", "u-123"), clock.getSeconds(), clock.getSeconds(),
                    clock.getSeconds() + 3600));
            assertNull(auth.authenticateSession("alias-2"));
        }
    }

    @Test
    void forgedMessageJwksUriIsRejectedOrIgnoredWhenExplicitlyConfigured() throws Exception {
        try (TestServer server = new TestServer()) {
            KeyPair keyPair = TestSupport.rsaKeyPair();
            server.route("/connect/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", keyPair.getPublic())));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            auth.getSessionStore().save(TestSupport.newSession(
                    "keep-1", "user-1", "sid-keep-1", "id-keep", clock.getSeconds()));
            Map<String, Object> claims = logoutClaims(config, "jti-forged", clock.getSeconds());
            claims.put("sid", "sid-keep-1");
            String token = TestSupport.logoutToken(keyPair.getPrivate(), "k1", claims);

            for (String forged : List.of(
                    "data:application/json;base64,e30=",
                    "file:///etc/passwd",
                    "/connect/jwks",
                    "http://evil.example/jwks",
                    "ftp://127.0.0.1/jwks")) {
                Map<String, Object> message = new LinkedHashMap<>();
                message.put("clientId", TestSupport.CLIENT_ID);
                message.put("token", token);
                message.put("jwksUri", forged);
                LogoutOutcome outcome = auth.handleLogoutMessage(
                        cn.tolim.brainid.oapi.sdk.crypto.Json.stringify(message));
                assertEquals(LogoutOutcome.Status.INVALID_MESSAGE, outcome.getStatus(), forged);
            }
            assertNotNull(auth.getSessionStore().findById("keep-1"));

            // Explicit configuration ignores the message override even when forged.
            Config explicit = TestSupport.configBuilder(server)
                    .logoutJwksUri(server.url("/connect/jwks")).build();
            Auth explicitAuth = TestSupport.auth(explicit, clock);
            explicitAuth.getSessionStore().save(TestSupport.newSession(
                    "keep-2", "user-1", "sid-keep-2", "id-keep-2", clock.getSeconds()));
            Map<String, Object> claims2 = logoutClaims(explicit, "jti-forged-2", clock.getSeconds());
            claims2.put("sid", "sid-keep-2");
            String token2 = TestSupport.logoutToken(keyPair.getPrivate(), "k1", claims2);
            Map<String, Object> message = new LinkedHashMap<>();
            message.put("clientId", TestSupport.CLIENT_ID);
            message.put("token", token2);
            message.put("jwksUri", "data:application/json;base64,e30=");
            LogoutOutcome outcome = explicitAuth.handleLogoutMessage(
                    cn.tolim.brainid.oapi.sdk.crypto.Json.stringify(message));
            assertEquals(LogoutOutcome.Status.OK, outcome.getStatus());
            assertEquals(1, outcome.getDeletedSessions());
        }
    }

    @Test
    void secretBearingModelsRedactToString() {
        Session session = new Session("sid-model", "user-1", "central", "secret-id-token",
                "secret-access-token", "secret-refresh-token", Map.of(), 1, 1, 2);
        String text = session.toString();
        assertTrue(text.contains("<redacted>"));
        assertFalse(text.contains("secret-id-token"));
        assertFalse(text.contains("secret-access-token"));
        assertFalse(text.contains("secret-refresh-token"));

        PendingLogin pending = new PendingLogin("state-visible", "nonce-visible",
                "secret-code-verifier", "/", 1, 2, null, "secret-state-hash");
        text = pending.toString();
        assertTrue(text.contains("<redacted>"));
        assertFalse(text.contains("secret-code-verifier"));
        assertFalse(text.contains("secret-state-hash"));
        assertTrue(text.contains("state-visible"));

        AccessToken token = new AccessToken("secret-openapi-token", 7200, 1);
        text = token.toString();
        assertTrue(text.contains("<redacted>"));
        assertFalse(text.contains("secret-openapi-token"));
    }

    @Test
    void crossBrowserCallbacksAreRejectedAcrossProtocols() throws Exception {
        try (TestServer server = new TestServer()) {
            KeyPair keyPair = TestSupport.rsaKeyPair();
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);

            // OIDC: missing state cookie is rejected.
            Auth oidc = TestSupport.auth(TestSupport.configBuilder(server).build(), clock);
            var oidcStart = oidc.startLogin();
            assertThrows(InvalidRequest.class,
                    () -> oidc.handleCallback(Map.of("code", "c", "state", oidcStart.getState())));
            assertThrows(InvalidRequest.class,
                    () -> oidc.handleCallback(Map.of("code", "c", "state", oidcStart.getState()),
                            "attacker-cookie"));

            // CAS: missing/wrong state cookie is rejected; correct cookie succeeds.
            server.route("/connect/" + TestSupport.APP_CODE + "/cas/p3/serviceValidate",
                    req -> MockResponse.text(200,
                            "<cas:serviceResponse xmlns:cas=\"http://www.yale.edu/tp/cas\">"
                                    + "<cas:authenticationSuccess><cas:user>alice</cas:user>"
                                    + "<cas:attributes><cas:userId>u-1</cas:userId></cas:attributes>"
                                    + "</cas:authenticationSuccess></cas:serviceResponse>",
                            "application/xml"));
            Auth cas = TestSupport.auth(
                    TestSupport.configBuilder(server).protocol("cas").build(), clock);
            String casState = cas.startLogin().getState();
            assertThrows(InvalidRequest.class,
                    () -> cas.handleCallback(Map.of("ticket", "ST-1"), "attacker"));
            String casState2 = cas.startLogin().getState();
            assertEquals("u-1", cas.handleCallback(Map.of("ticket", "ST-1"), casState2)
                    .getSession().getSubject());
            assertNotNull(casState);

            // Form: missing/wrong state cookie is rejected; correct cookie succeeds.
            Auth form = TestSupport.auth(
                    TestSupport.configBuilder(server).protocol("form").build(), clock);
            form.startLogin();
            assertThrows(InvalidRequest.class, () -> form.handleCallback(
                    Map.of("username", "alice", "password", "pw")));
            assertThrows(InvalidRequest.class, () -> form.handleCallback(
                    Map.of("username", "alice", "password", "pw"), "attacker"));
            String formState = form.startLogin().getState();
            assertEquals("alice", form.handleCallback(
                    Map.of("username", "alice", "password", "pw"), formState)
                    .getSession().getSubject());
            assertNotNull(keyPair);
        }
    }
}
