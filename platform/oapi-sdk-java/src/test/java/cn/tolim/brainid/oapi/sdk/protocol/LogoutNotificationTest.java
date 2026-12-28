package cn.tolim.brainid.oapi.sdk.protocol;

import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MockResponse;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MutableClock;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.TestServer;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import cn.tolim.brainid.oapi.sdk.auth.Auth;
import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.crypto.Json;
import cn.tolim.brainid.oapi.sdk.crypto.UrlCodec;
import cn.tolim.brainid.oapi.sdk.error.InvalidRequest;
import cn.tolim.brainid.oapi.sdk.error.InvalidToken;
import cn.tolim.brainid.oapi.sdk.error.ServerError;
import cn.tolim.brainid.oapi.sdk.model.HttpResponse;
import cn.tolim.brainid.oapi.sdk.model.LogoutTokenOutcome;
import cn.tolim.brainid.oapi.sdk.model.Request;

class LogoutNotificationTest {
    static KeyPair key1;
    static KeyPair key2;
    static KeyPair key3;

    @BeforeAll
    static void generateKeys() {
        key1 = TestSupport.rsaKeyPair();
        key2 = TestSupport.rsaKeyPair();
        key3 = TestSupport.rsaKeyPair();
    }

    private static Map<String, Object> baseClaims(Config config, long now, String jti,
                                                  String sid, String sub) {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", config.getIssuer());
        claims.put("aud", List.of("other-app", TestSupport.CLIENT_ID));
        claims.put("iat", now);
        claims.put("jti", jti);
        if (sub != null) {
            claims.put("sub", sub);
        }
        if (sid != null) {
            claims.put("sid", sid);
        }
        claims.put("events", TestSupport.backchannelEvents());
        return claims;
    }

    private static Request postJwt(String token) {
        return Request.builder()
                .method("POST")
                .path("/logout/connect/back-channel/demo-app")
                .contentType("application/jwt")
                .body(token)
                .build();
    }

    private static void assertError(HttpResponse response, int status, String error) {
        assertEquals(status, response.getStatus());
        assertEquals("application/json", response.getHeader("Content-Type"));
        assertEquals("no-store", response.getHeader("Cache-Control"));
        Map<String, Object> body = TestSupport.jsonObject(response.getBodyText());
        assertNotNull(body);
        assertEquals(error, body.get("error"));
        if (status != 405) {
            assertNotNull(body.get("error_description"));
        }
    }

    @Test
    void rawJwtDeletesSessionsBySidAndIsIdempotent() throws Exception {
        try (TestServer server = new TestServer()) {
            server.route("/connect/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", key1.getPublic())));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            auth.getSessionStore().save(TestSupport.newSession("sess-1", "user-1", "sid-1", "id-1",
                    clock.getSeconds()));
            auth.getSessionStore().save(TestSupport.newSession("sess-2", "user-2", "sid-1", "id-2",
                    clock.getSeconds()));
            auth.getSessionStore().save(TestSupport.newSession("sess-3", "user-1", "sid-2", "id-3",
                    clock.getSeconds()));
            String token = TestSupport.logoutToken(key1.getPrivate(), "k1",
                    baseClaims(config, clock.getSeconds(), "jti-1", "sid-1", "user-1"));
            HttpResponse response = auth.handleLogoutNotification(postJwt(token));
            assertEquals(200, response.getStatus());
            assertEquals("application/json", response.getHeader("Content-Type"));
            assertEquals("no-store", response.getHeader("Cache-Control"));
            Map<String, Object> body = TestSupport.jsonObject(response.getBodyText());
            assertEquals(Boolean.TRUE, body.get("ok"));
            assertFalse(body.containsKey("duplicate"));
            assertNull(auth.getSessionStore().findById("sess-1"));
            assertNull(auth.getSessionStore().findById("sess-2"));
            assertNotNull(auth.getSessionStore().findById("sess-3"));
            assertTrue(auth.getRevocationStore().revokedSid("sid-1"));
            assertFalse(auth.getRevocationStore().revokedSubject("user-1"));

            // Duplicate jti returns 200 duplicate=true and does not delete newer sessions.
            auth.getSessionStore().save(TestSupport.newSession("sess-new", "user-1", "sid-1", "id-new",
                    clock.getSeconds()));
            HttpResponse duplicate = auth.handleLogoutNotification(postJwt(token));
            assertEquals(200, duplicate.getStatus());
            Map<String, Object> duplicateBody = TestSupport.jsonObject(duplicate.getBodyText());
            assertEquals(Boolean.TRUE, duplicateBody.get("ok"));
            assertEquals(Boolean.TRUE, duplicateBody.get("duplicate"));
            assertNotNull(auth.getSessionStore().findById("sess-new"));

            // Same jti with a different sid is still a duplicate.
            Map<String, Object> otherClaims = baseClaims(config, clock.getSeconds(), "jti-1", "sid-3", "user-3");
            HttpResponse duplicate2 = auth.handleLogoutNotification(postJwt(
                    TestSupport.logoutToken(key1.getPrivate(), "k1", otherClaims)));
            assertEquals(Boolean.TRUE, TestSupport.jsonObject(duplicate2.getBodyText()).get("duplicate"));
            assertNoSessionsDeleted(auth, "sess-new");
        }
    }

    private static void assertNoSessionsDeleted(Auth auth, String sessionId) {
        assertNotNull(auth.getSessionStore().findById(sessionId));
    }

    @Test
    void formQueryJsonAndFallbackTokenExtraction() throws Exception {
        try (TestServer server = new TestServer()) {
            server.route("/connect/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", key1.getPublic())));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);

            // Form body with charset parameter.
            Map<String, Object> claimsA = baseClaims(config, clock.getSeconds(), "jti-form", "sid-form", "u-form");
            String tokenA = TestSupport.logoutToken(key1.getPrivate(), "k1", claimsA);
            HttpResponse form = auth.handleLogoutNotification(Request.builder()
                    .method("POST")
                    .contentType("application/x-www-form-urlencoded; charset=UTF-8")
                    .body("logout_token=" + UrlCodec.encode(tokenA))
                    .build());
            assertEquals(200, form.getStatus());
            assertEquals(Boolean.TRUE, TestSupport.jsonObject(form.getBodyText()).get("ok"));

            // Query fallback when form body does not contain logout_token.
            Map<String, Object> claimsB = baseClaims(config, clock.getSeconds(), "jti-query", "sid-query", "u-query");
            String tokenB = TestSupport.logoutToken(key1.getPrivate(), "k1", claimsB);
            HttpResponse queryFallback = auth.handleLogoutNotification(Request.builder()
                    .method("POST")
                    .contentType("application/x-www-form-urlencoded")
                    .query(Map.of("logout_token", tokenB))
                    .body("other=value")
                    .build());
            assertEquals(200, queryFallback.getStatus());

            // Unknown/missing content type falls back to form parsing.
            Map<String, Object> claimsC = baseClaims(config, clock.getSeconds(), "jti-other", "sid-other", "u-other");
            String tokenC = TestSupport.logoutToken(key1.getPrivate(), "k1", claimsC);
            HttpResponse other = auth.handleLogoutNotification(Request.builder()
                    .method("POST")
                    .contentType("text/plain")
                    .body("logout_token=" + UrlCodec.encode(tokenC))
                    .build());
            assertEquals(200, other.getStatus());

            // Missing content type also tries query fallback.
            Map<String, Object> claimsD = baseClaims(config, clock.getSeconds(), "jti-missing-ct", "sid-missing-ct", "u4");
            String tokenD = TestSupport.logoutToken(key1.getPrivate(), "k1", claimsD);
            HttpResponse missingContentType = auth.handleLogoutNotification(Request.builder()
                    .method("POST")
                    .query(Map.of("logout_token", tokenD))
                    .body("")
                    .build());
            assertEquals(200, missingContentType.getStatus());

            // application/json extraction.
            Map<String, Object> claimsE = baseClaims(config, clock.getSeconds(), "jti-json", "sid-json", "u-json");
            String tokenE = TestSupport.logoutToken(key1.getPrivate(), "k1", claimsE);
            HttpResponse json = auth.handleLogoutNotification(Request.builder()
                    .method("POST")
                    .contentType("application/json; charset=utf-8")
                    .body(Json.stringify(Map.of("logout_token", tokenE)))
                    .build());
            assertEquals(200, json.getStatus());

            // application/jwt with charset and surrounding whitespace.
            Map<String, Object> claimsF = baseClaims(config, clock.getSeconds(), "jti-jwt-params", "sid-jwt-params", "u6");
            String tokenF = TestSupport.logoutToken(key1.getPrivate(), "k1", claimsF);
            HttpResponse jwtParams = auth.handleLogoutNotification(Request.builder()
                    .method("POST")
                    .contentType("application/jwt; charset=utf-8")
                    .body("  \n" + tokenF + "\n ")
                    .build());
            assertEquals(200, jwtParams.getStatus());

            // Empty / malformed bodies.
            assertError(auth.handleLogoutNotification(Request.builder()
                    .method("POST").contentType("application/jwt").body("   ").build()),
                    400, "invalid_request");
            assertError(auth.handleLogoutNotification(Request.builder()
                    .method("POST").contentType("application/json").body("{not-json").build()),
                    400, "invalid_request");
            assertError(auth.handleLogoutNotification(Request.builder()
                    .method("POST").contentType("application/json").body("{}").build()),
                    400, "invalid_request");
            assertError(auth.handleLogoutNotification(Request.builder()
                    .method("POST").contentType("application/json")
                    .body("{\"logout_token\":123}").build()),
                    400, "invalid_request");
            assertError(auth.handleLogoutNotification(Request.builder()
                    .method("POST").contentType("application/x-www-form-urlencoded").body("x=1").build()),
                    400, "invalid_request");
            assertError(auth.handleLogoutNotification(Request.builder()
                    .method("POST").contentType("text/plain").body("nothing").build()),
                    400, "invalid_request");

            // Body size limit (128 KiB).
            byte[] large = new byte[128 * 1024 + 1];
            Arrays.fill(large, (byte) 'a');
            HttpResponse tooLarge = auth.handleLogoutNotification(Request.builder()
                    .method("POST").contentType("application/jwt").body(large).build());
            assertError(tooLarge, 400, "invalid_request");
            assertEquals("body too large", TestSupport.jsonObject(tooLarge.getBodyText()).get("error_description"));

            // Method not allowed.
            HttpResponse wrongMethod = auth.handleLogoutNotification(Request.builder()
                    .method("GET").contentType("application/jwt").body(tokenA).build());
            assertError(wrongMethod, 405, "method_not_allowed");
            assertEquals("POST", wrongMethod.getHeader("Allow"));
        }
    }

    @Test
    void subOnlyTokenDeletesAllSubjectSessions() throws Exception {
        try (TestServer server = new TestServer()) {
            server.route("/connect/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", key1.getPublic())));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            auth.getSessionStore().save(TestSupport.newSession("s1", "user-1", "sid-a", "id-a", clock.getSeconds()));
            auth.getSessionStore().save(TestSupport.newSession("s2", "user-1", "sid-b", "id-b", clock.getSeconds()));
            auth.getSessionStore().save(TestSupport.newSession("s3", "user-2", "sid-c", "id-c", clock.getSeconds()));
            Map<String, Object> claims = baseClaims(config, clock.getSeconds(), "jti-sub", null, "user-1");
            LogoutTokenOutcome outcome = auth.processLogoutToken(
                    TestSupport.logoutToken(key1.getPrivate(), "k1", claims));
            assertEquals(LogoutTokenOutcome.Kind.OK, outcome.getKind());
            assertEquals(2, outcome.getDeletedSessions());
            assertNull(auth.getSessionStore().findById("s1"));
            assertNull(auth.getSessionStore().findById("s2"));
            assertNotNull(auth.getSessionStore().findById("s3"));
            assertTrue(auth.getRevocationStore().revokedSubject("user-1"));
            assertFalse(auth.getRevocationStore().revokedSid("sid-a"));
        }
    }

    @Test
    void invalidLogoutTokensReturn400AndDoNotDeleteSessions() throws Exception {
        try (TestServer server = new TestServer()) {
            server.route("/connect/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", key1.getPublic())));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            auth.getSessionStore().save(TestSupport.newSession("keep", "user-1", "sid-1", "id-1",
                    clock.getSeconds()));

            List<String> badTokens = new ArrayList<>();
            // Bad signature: signed with key2 but claims kid k1.
            badTokens.add(TestSupport.logoutToken(key2.getPrivate(), "k1",
                    baseClaims(config, clock.getSeconds(), "bad-sig", "sid-1", "user-1")));
            Map<String, Object> wrongIss = baseClaims(config, clock.getSeconds(), "wrong-iss", "sid-1", "user-1");
            wrongIss.put("iss", "https://other.example/connect/demo-app");
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", wrongIss));
            Map<String, Object> wrongIssType = baseClaims(config, clock.getSeconds(), "wrong-iss-type", "sid-1", "user-1");
            wrongIssType.put("iss", 123);
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", wrongIssType));
            Map<String, Object> wrongAud = baseClaims(config, clock.getSeconds(), "wrong-aud", "sid-1", "user-1");
            wrongAud.put("aud", "other-client");
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", wrongAud));
            Map<String, Object> wrongAudArray = baseClaims(config, clock.getSeconds(), "wrong-aud-arr", "sid-1", "user-1");
            wrongAudArray.put("aud", List.of("a", "b"));
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", wrongAudArray));
            Map<String, Object> wrongAudType = baseClaims(config, clock.getSeconds(), "wrong-aud-type", "sid-1", "user-1");
            wrongAudType.put("aud", 123);
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", wrongAudType));
            Map<String, Object> missingJti = baseClaims(config, clock.getSeconds(), "x", "sid-1", "user-1");
            missingJti.remove("jti");
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", missingJti));
            Map<String, Object> emptyJti = baseClaims(config, clock.getSeconds(), "", "sid-1", "user-1");
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", emptyJti));
            Map<String, Object> nonce = baseClaims(config, clock.getSeconds(), "has-nonce", "sid-1", "user-1");
            nonce.put("nonce", "n-1");
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", nonce));
            Map<String, Object> missingEvents = baseClaims(config, clock.getSeconds(), "no-events", "sid-1", "user-1");
            missingEvents.remove("events");
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", missingEvents));
            Map<String, Object> eventsString = baseClaims(config, clock.getSeconds(), "events-str", "sid-1", "user-1");
            eventsString.put("events", "nope");
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", eventsString));
            Map<String, Object> eventsMissingKey = baseClaims(config, clock.getSeconds(), "events-empty", "sid-1", "user-1");
            eventsMissingKey.put("events", Map.of("other", Map.of()));
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", eventsMissingKey));
            Map<String, Object> eventsBadValue = baseClaims(config, clock.getSeconds(), "events-bad-val", "sid-1", "user-1");
            eventsBadValue.put("events", Map.of("http://schemas.openid.net/event/backchannel-logout", "x"));
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", eventsBadValue));
            Map<String, Object> wrongTypClaims = baseClaims(config, clock.getSeconds(), "wrong-typ", "sid-1", "user-1");
            badTokens.add(TestSupport.signJwt(TestSupport.jwtHeader("k1", "JWT"), wrongTypClaims, key1.getPrivate()));
            Map<String, Object> missingTypClaims = baseClaims(config, clock.getSeconds(), "missing-typ", "sid-1", "user-1");
            badTokens.add(TestSupport.signJwt(TestSupport.jwtHeader("k1", null), missingTypClaims, key1.getPrivate()));
            Map<String, Object> futureIat = baseClaims(config, clock.getSeconds() + 61, "future-iat", "sid-1", "user-1");
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", futureIat));
            Map<String, Object> missingIat = baseClaims(config, clock.getSeconds(), "missing-iat", "sid-1", "user-1");
            missingIat.remove("iat");
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", missingIat));
            Map<String, Object> iatString = baseClaims(config, clock.getSeconds(), "iat-string", "sid-1", "user-1");
            iatString.put("iat", "1700000000");
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", iatString));
            Map<String, Object> expired = baseClaims(config, clock.getSeconds(), "expired", "sid-1", "user-1");
            expired.put("exp", clock.getSeconds() - 61);
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", expired));
            Map<String, Object> expBoundary = baseClaims(config, clock.getSeconds(), "exp-boundary", "sid-1", "user-1");
            expBoundary.put("exp", clock.getSeconds() - 60);
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", expBoundary));
            Map<String, Object> missingSubSid = baseClaims(config, clock.getSeconds(), "no-sub-sid", null, null);
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", missingSubSid));
            Map<String, Object> emptySubSid = baseClaims(config, clock.getSeconds(), "empty-sub-sid", "", "");
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", emptySubSid));
            Map<String, Object> subNumber = baseClaims(config, clock.getSeconds(), "sub-number", "sid-1", "user-1");
            subNumber.put("sub", 42);
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", subNumber));
            Map<String, Object> sidNumber = baseClaims(config, clock.getSeconds(), "sid-number", "sid-1", "user-1");
            sidNumber.put("sid", 42);
            badTokens.add(TestSupport.logoutToken(key1.getPrivate(), "k1", sidNumber));
            Map<String, Object> algNoneClaims = baseClaims(config, clock.getSeconds(), "alg-none", "sid-1", "user-1");
            Map<String, Object> algNoneHeader = TestSupport.jwtHeader("k1", "logout+jwt");
            algNoneHeader.put("alg", "none");
            badTokens.add(TestSupport.signJwt(algNoneHeader, algNoneClaims, key1.getPrivate()));
            badTokens.add("not-a-jwt");
            badTokens.add("a.b");
            badTokens.add("!!!.@@@.###");

            int index = 0;
            for (String token : badTokens) {
                HttpResponse response = auth.handleLogoutNotification(postJwt(token));
                assertError(response, 400, "invalid_request");
                String description = String.valueOf(
                        TestSupport.jsonObject(response.getBodyText()).get("error_description"));
                assertFalse(description.contains(TestSupport.CLIENT_SECRET));
                assertNotNull(auth.getSessionStore().findById("keep"), "token case " + index);
                index++;
            }
            // Invalid token did not reserve jti: same jti now works normally.
            Map<String, Object> reuseJti = baseClaims(config, clock.getSeconds(), "bad-sig", "sid-1", "user-1");
            LogoutTokenOutcome outcome = auth.processLogoutToken(
                    TestSupport.logoutToken(key1.getPrivate(), "k1", reuseJti));
            assertEquals(LogoutTokenOutcome.Kind.OK, outcome.getKind());
            assertEquals(1, outcome.getDeletedSessions());
        }
    }

    @Test
    void boundaryTimesWithinSkewAreAccepted() throws Exception {
        try (TestServer server = new TestServer()) {
            server.route("/connect/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", key1.getPublic())));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            Map<String, Object> claims = baseClaims(config, clock.getSeconds() + 60, "boundary-iat", "sid-b", "u-b");
            claims.put("exp", clock.getSeconds() - 59);
            LogoutTokenOutcome outcome = auth.processLogoutToken(
                    TestSupport.logoutToken(key1.getPrivate(), "k1", claims));
            assertEquals(LogoutTokenOutcome.Kind.OK, outcome.getKind());
        }
    }

    @Test
    void kidRotationUnknownKidAndKidlessTokensRefreshJwks() throws Exception {
        try (TestServer server = new TestServer()) {
            AtomicReference<Map<String, Object>> jwksDoc =
                    new AtomicReference<>(TestSupport.jwks("k1", key1.getPublic()));
            server.route("/connect/jwks", req -> MockResponse.json(200, jwksDoc.get()));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);

            // Unknown kid triggers forced refresh; still unknown -> 400.
            Map<String, Object> claimsK2 = baseClaims(config, clock.getSeconds(), "jti-k2", "sid-1", "user-1");
            String tokenK2 = TestSupport.logoutToken(key2.getPrivate(), "k2", claimsK2);
            assertThrows(InvalidToken.class, () -> auth.processLogoutToken(tokenK2));
            // Initial fetch plus the forced refresh for the unknown kid.
            assertEquals(2, server.requestsTo("/connect/jwks").size());

            // Rotate JWKS: cache still has k1, unknown kid k2 forces refresh and succeeds.
            Map<String, Object> rotated = new LinkedHashMap<>();
            rotated.put("keys", List.of(
                    TestSupport.jwk("k1", key1.getPublic()),
                    TestSupport.jwk("k2", key2.getPublic())));
            jwksDoc.set(rotated);
            HttpResponse ok = auth.handleLogoutNotification(postJwt(tokenK2));
            assertEquals(200, ok.getStatus());
            assertEquals(Boolean.TRUE, TestSupport.jsonObject(ok.getBodyText()).get("ok"));
            assertEquals(3, server.requestsTo("/connect/jwks").size());

            // Kid-less token: initial cached k1 does not verify key2 -> refresh retry succeeds.
            Map<String, Object> claimsKidless = baseClaims(config, clock.getSeconds(), "jti-kidless", "sid-2", "user-2");
            String kidless = TestSupport.signJwt(TestSupport.jwtHeader(null, "logout+jwt"), claimsKidless,
                    key2.getPrivate());
            // Current JWKS contains k2 too, so verification succeeds from cache.
            assertEquals(LogoutTokenOutcome.Kind.OK, auth.processLogoutToken(kidless).getKind());

            // New auth with stale cache containing only k1; kidless token signed with k2 triggers refresh.
            jwksDoc.set(TestSupport.jwks("k1", key1.getPublic()));
            Auth auth2 = TestSupport.auth(config, clock);
            Map<String, Object> claimsKidless2 = baseClaims(config, clock.getSeconds(), "jti-kidless-2", "sid-3", "u3");
            String kidless2 = TestSupport.signJwt(TestSupport.jwtHeader(null, "logout+jwt"), claimsKidless2,
                    key2.getPrivate());
            assertThrows(InvalidToken.class, () -> auth2.processLogoutToken(kidless2));
            jwksDoc.set(rotated);
            assertEquals(LogoutTokenOutcome.Kind.OK, auth2.processLogoutToken(kidless2).getKind());
        }
    }

    @Test
    void singleJwkDocumentAndNonRsaKeysAreHandled() throws Exception {
        try (TestServer server = new TestServer()) {
            Map<String, Object> mixed = new LinkedHashMap<>();
            Map<String, Object> ecKey = new LinkedHashMap<>();
            ecKey.put("kty", "EC");
            ecKey.put("kid", "k3");
            ecKey.put("crv", "P-256");
            mixed.put("keys", List.of(ecKey, TestSupport.jwk("k3", key3.getPublic())));
            server.route("/connect/jwks", req -> MockResponse.json(200, mixed));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            Map<String, Object> claims = baseClaims(config, clock.getSeconds(), "jti-mixed", "sid-1", "user-1");
            String token = TestSupport.logoutToken(key3.getPrivate(), "k3", claims);
            assertEquals(LogoutTokenOutcome.Kind.OK, auth.processLogoutToken(token).getKind());

            // Single JWK object document (no keys wrapper).
            try (TestServer singleServer = new TestServer()) {
                singleServer.route("/connect/jwks",
                        req -> MockResponse.json(200, TestSupport.jwk("k1", key1.getPublic())));
                Config singleConfig = TestSupport.configBuilder(singleServer).build();
                Auth singleAuth = TestSupport.auth(singleConfig, clock);
                Map<String, Object> singleClaims = baseClaims(singleConfig, clock.getSeconds(),
                        "jti-single", "sid-1", "user-1");
                String singleToken = TestSupport.logoutToken(key1.getPrivate(), "k1", singleClaims);
                assertEquals(LogoutTokenOutcome.Kind.OK, singleAuth.processLogoutToken(singleToken).getKind());
            }
        }
    }

    @Test
    void jwksFailuresReturnServerError() throws Exception {
        try (TestServer server = new TestServer()) {
            server.route("/connect/jwks", req -> MockResponse.text(503, "unavailable", "text/plain"));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            Map<String, Object> claims = baseClaims(config, clock.getSeconds(), "jti-500", "sid-1", "user-1");
            String token = TestSupport.logoutToken(key1.getPrivate(), "k1", claims);
            assertThrows(ServerError.class, () -> auth.processLogoutToken(token));
            HttpResponse response = auth.handleLogoutNotification(postJwt(token));
            assertError(response, 500, "server_error");
            assertTrue(String.valueOf(TestSupport.jsonObject(response.getBodyText()).get("error_description"))
                    .contains("JWKS"));

            // Connection failure also maps to 500 server_error.
            Config unreachable = TestSupport.configBuilder("http://127.0.0.1:1").build();
            Auth unreachableAuth = TestSupport.auth(unreachable, clock);
            Map<String, Object> claims2 = baseClaims(unreachable, clock.getSeconds(), "jti-net", "sid-1", "user-1");
            String token2 = TestSupport.logoutToken(key1.getPrivate(), "k1", claims2);
            HttpResponse networkResponse = unreachableAuth.handleLogoutNotification(postJwt(token2));
            assertError(networkResponse, 500, "server_error");
        }
    }

    @Test
    void jwksUriPriorityRules() throws Exception {
        try (TestServer server = new TestServer()) {
            server.route("/connect/jwks", req -> MockResponse.json(500, Map.of("error", "boom")));
            server.route("/override-jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", key1.getPublic())));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);

            // Explicit logout_jwks_uri wins over the per-call override.
            Config explicitConfig = TestSupport.configBuilder(server)
                    .logoutJwksUri(server.url("/override-jwks"))
                    .build();
            Auth explicitAuth = TestSupport.auth(explicitConfig, clock);
            Map<String, Object> claims = baseClaims(explicitConfig, clock.getSeconds(), "jti-explicit", "sid-1", "u1");
            String token = TestSupport.logoutToken(key1.getPrivate(), "k1", claims);
            LogoutTokenOutcome outcome = explicitAuth.processLogoutToken(token, server.url("/connect/jwks"));
            assertEquals(LogoutTokenOutcome.Kind.OK, outcome.getKind());
            assertEquals(0, server.requestsTo("/connect/jwks").size());

            // Without explicit config, override URI is used (default URI would 500).
            Config defaultConfig = TestSupport.configBuilder(server).build();
            Auth defaultAuth = TestSupport.auth(defaultConfig, clock);
            Map<String, Object> claims2 = baseClaims(defaultConfig, clock.getSeconds(), "jti-override", "sid-2", "u2");
            String token2 = TestSupport.logoutToken(key1.getPrivate(), "k1", claims2);
            LogoutTokenOutcome ok = defaultAuth.processLogoutToken(token2, server.url("/override-jwks"));
            assertEquals(LogoutTokenOutcome.Kind.OK, ok.getKind());
            assertEquals(0, server.requestsTo("/connect/jwks").size());

            // Default URI is used when no override and no explicit config.
            Map<String, Object> claims3 = baseClaims(defaultConfig, clock.getSeconds(), "jti-default", "sid-3", "u3");
            String token3 = TestSupport.logoutToken(key1.getPrivate(), "k1", claims3);
            assertThrows(ServerError.class, () -> defaultAuth.processLogoutToken(token3));

            // Invalid override URL is an invalid request.
            assertThrows(InvalidRequest.class,
                    () -> defaultAuth.processLogoutToken(token3, "ftp://bad/jwks"));
        }
    }

    @Test
    void testChallengeReturnsHmacProofWithoutSideEffects() throws Exception {
        try (TestServer server = new TestServer()) {
            server.route("/connect/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", key1.getPublic())));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            auth.getSessionStore().save(TestSupport.newSession("sess-1", "user-1", "sid-1", "id-1",
                    clock.getSeconds()));

            Map<String, Object> claims = baseClaims(config, clock.getSeconds(), "challenge-jti", "sid-1", "user-1");
            claims.put("brainid_test", true);
            String token = TestSupport.logoutToken(key1.getPrivate(), "k1", claims);
            String expectedProof = Auth.computeTestProof("challenge-jti", TestSupport.CLIENT_SECRET);
            assertTrue(expectedProof.matches("[0-9a-f]{64}"));
            HttpResponse response = auth.handleLogoutNotification(postJwt(token));
            assertEquals(200, response.getStatus());
            Map<String, Object> body = TestSupport.jsonObject(response.getBodyText());
            assertEquals(expectedProof, body.get("proof"));
            assertEquals(Boolean.TRUE, body.get("test"));
            assertNotNull(auth.getSessionStore().findById("sess-1"));
            assertFalse(auth.getRevocationStore().revokedSid("sid-1"));
            // Repeating the challenge is not a duplicate.
            HttpResponse second = auth.handleLogoutNotification(postJwt(token));
            assertEquals(expectedProof, TestSupport.jsonObject(second.getBodyText()).get("proof"));
            assertNull(TestSupport.jsonObject(second.getBodyText()).get("duplicate"));

            // Test challenge did not consume jti, so a real logout with same jti deletes the session.
            Map<String, Object> normal = baseClaims(config, clock.getSeconds(), "challenge-jti", "sid-1", "user-1");
            LogoutTokenOutcome normalOutcome = auth.processLogoutToken(
                    TestSupport.logoutToken(key1.getPrivate(), "k1", normal));
            assertEquals(LogoutTokenOutcome.Kind.OK, normalOutcome.getKind());
            assertNull(auth.getSessionStore().findById("sess-1"));

            // sub=brainid:slo-verification also triggers the challenge.
            Map<String, Object> verification = baseClaims(config, clock.getSeconds(), "verification-jti",
                    "sid-2", "brainid:slo-verification");
            LogoutTokenOutcome verificationOutcome = auth.processLogoutToken(
                    TestSupport.logoutToken(key1.getPrivate(), "k1", verification));
            assertEquals(LogoutTokenOutcome.Kind.TEST_CHALLENGE, verificationOutcome.getKind());
            assertEquals(Auth.computeTestProof("verification-jti", TestSupport.CLIENT_SECRET),
                    verificationOutcome.getProof());

            // brainid_test must be boolean true, not a string.
            auth.getSessionStore().save(TestSupport.newSession("sess-3", "user-3", "sid-3", "id-3",
                    clock.getSeconds()));
            Map<String, Object> stringFlag = baseClaims(config, clock.getSeconds(), "string-flag", "sid-3", "user-3");
            stringFlag.put("brainid_test", "true");
            LogoutTokenOutcome stringFlagOutcome = auth.processLogoutToken(
                    TestSupport.logoutToken(key1.getPrivate(), "k1", stringFlag));
            assertEquals(LogoutTokenOutcome.Kind.OK, stringFlagOutcome.getKind());
            assertNull(auth.getSessionStore().findById("sess-3"));

            // Invalid test token claims still fail validation.
            Map<String, Object> invalidTest = baseClaims(config, clock.getSeconds(), "invalid-test", "sid-1", "user-1");
            invalidTest.put("brainid_test", true);
            invalidTest.remove("events");
            HttpResponse invalidResponse = auth.handleLogoutNotification(postJwt(
                    TestSupport.logoutToken(key1.getPrivate(), "k1", invalidTest)));
            assertError(invalidResponse, 400, "invalid_request");

            // Proof helper parity and verification.
            assertEquals(expectedProof, auth.computeTestProof("challenge-jti"));
            assertTrue(auth.verifyTestProof(expectedProof, "challenge-jti"));
            assertTrue(Auth.verifyTestProof(expectedProof, "challenge-jti", TestSupport.CLIENT_SECRET));
            assertFalse(auth.verifyTestProof(expectedProof.toUpperCase(), "challenge-jti"));
            assertFalse(auth.verifyTestProof(expectedProof, "other-jti"));
            assertFalse(Auth.verifyTestProof(expectedProof, "challenge-jti", "other-secret"));
            assertFalse(auth.verifyTestProof(null, "challenge-jti"));
            assertFalse(auth.verifyTestProof(expectedProof, null));
        }
    }

    @Test
    void unknownSidOrSubValidTokenIsStillOk() throws Exception {
        try (TestServer server = new TestServer()) {
            server.route("/connect/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", key1.getPublic())));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            Map<String, Object> claims = baseClaims(config, clock.getSeconds(), "jti-unknown-sid",
                    "sid-does-not-exist", "user-1");
            HttpResponse response = auth.handleLogoutNotification(postJwt(
                    TestSupport.logoutToken(key1.getPrivate(), "k1", claims)));
            assertEquals(200, response.getStatus());
            assertEquals(Boolean.TRUE, TestSupport.jsonObject(response.getBodyText()).get("ok"));
            assertTrue(auth.getRevocationStore().revokedSid("sid-does-not-exist"));

            Map<String, Object> subClaims = baseClaims(config, clock.getSeconds(), "jti-unknown-sub",
                    null, "user-does-not-exist");
            HttpResponse subResponse = auth.handleLogoutNotification(postJwt(
                    TestSupport.logoutToken(key1.getPrivate(), "k1", subClaims)));
            assertEquals(200, subResponse.getStatus());
            assertTrue(auth.getRevocationStore().revokedSubject("user-does-not-exist"));
        }
    }
}
