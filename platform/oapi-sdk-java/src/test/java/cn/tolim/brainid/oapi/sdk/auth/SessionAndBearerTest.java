package cn.tolim.brainid.oapi.sdk.auth;

import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MockResponse;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MutableClock;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.RecordedRequest;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.TestServer;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.crypto.UrlCodec;
import cn.tolim.brainid.oapi.sdk.model.AuthenticatedPrincipal;
import cn.tolim.brainid.oapi.sdk.model.HttpResponse;
import cn.tolim.brainid.oapi.sdk.model.Request;
import cn.tolim.brainid.oapi.sdk.model.Session;

class SessionAndBearerTest {
    static KeyPair key1;
    static KeyPair key2;

    @BeforeAll
    static void generateKeys() {
        key1 = TestSupport.rsaKeyPair();
        key2 = TestSupport.rsaKeyPair();
    }

    private static void routeAppJwks(TestServer server) {
        server.route("/connect/demo-app/jwks",
                req -> MockResponse.json(200, TestSupport.jwks("k1", key1.getPublic())));
    }

    private static Map<String, Object> bearerClaims(Config config, long now, String jti,
                                                    String sid, String sub) {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", config.getIssuer());
        claims.put("aud", TestSupport.CLIENT_ID);
        claims.put("sub", sub);
        claims.put("sid", sid);
        claims.put("jti", jti);
        claims.put("iat", now);
        claims.put("exp", now + 3600);
        claims.put("nbf", now - 60);
        claims.put("scope", "openid profile");
        return claims;
    }

    private static String bearerToken(Config config, long now, String jti, String sid, String sub) {
        return TestSupport.signJwt(TestSupport.jwtHeader("k1", "JWT"),
                bearerClaims(config, now, jti, sid, sub), key1.getPrivate());
    }

    @Test
    void authenticateSessionChecksExpiryAndRevocation() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            Session session = new Session("sess-1", "user-1", "sid-1", "id-1", "access-1", null,
                    Map.of("sub", "user-1"), clock.getSeconds(), clock.getSeconds(),
                    clock.getSeconds() + 10);
            auth.getSessionStore().save(session);
            clock.advanceSeconds(5);
            Session authenticated = auth.authenticateSession("sess-1");
            assertNotNull(authenticated);
            assertEquals(clock.getSeconds(), authenticated.getLastAccessedAt());
            clock.advanceSeconds(5); // now == expires_at
            assertNull(auth.authenticateSession("sess-1"));
            assertNull(auth.getSessionStore().findById("sess-1"));

            auth.getSessionStore().save(TestSupport.newSession("sess-2", "user-2", "sid-2", "id-2",
                    clock.getSeconds()));
            auth.getRevocationStore().markRevokedSid("sid-2", 60);
            assertNull(auth.authenticateSession("sess-2"));
            assertNull(auth.getSessionStore().findById("sess-2"));

            auth.getSessionStore().save(TestSupport.newSession("sess-3", "user-3", "sid-3", "id-3",
                    clock.getSeconds()));
            auth.getRevocationStore().markRevokedSubject("user-3", 60);
            assertNull(auth.authenticateSession("sess-3"));
            assertNull(auth.getSessionStore().findById("sess-3"));

            assertNull(auth.authenticateSession("unknown"));
            assertNull(auth.authenticateSession(null));
            assertNull(auth.authenticateSession(""));
        }
    }

    @Test
    void authenticateSessionHonorsIntrospectionWhenEnabled() throws Exception {
        try (TestServer server = new TestServer()) {
            routeAppJwks(server);
            AtomicReference<MockResponse> introspectResponse =
                    new AtomicReference<>(MockResponse.json(200, Map.of("active", true, "sub", "user-1")));
            server.route("/connect/demo-app/introspect", req -> introspectResponse.get());
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).introspectionEnabled(true).build();
            Auth auth = TestSupport.auth(config, clock);
            Session session = TestSupport.newSession("sess-1", "user-1", "sid-1", "id-1", clock.getSeconds());
            auth.getSessionStore().save(session);
            assertNotNull(auth.authenticateSession("sess-1"));
            List<RecordedRequest> requests = server.requestsTo("/connect/demo-app/introspect");
            assertEquals(1, requests.size());
            RecordedRequest request = requests.get(0);
            assertEquals("POST", request.method);
            String expectedBasic = Base64.getEncoder().encodeToString(
                    (TestSupport.CLIENT_ID + ":" + TestSupport.CLIENT_SECRET).getBytes(StandardCharsets.UTF_8));
            assertEquals("Basic " + expectedBasic, request.header("Authorization"));
            assertTrue(request.header("Content-Type").startsWith("application/x-www-form-urlencoded"));
            Map<String, String> form = UrlCodec.parseForm(request.body);
            assertEquals("access-sess-1", form.get("token"));
            assertEquals("access_token", form.get("token_type_hint"));

            // inactive -> session deleted and null
            introspectResponse.set(MockResponse.json(200, Map.of("active", false)));
            assertNull(auth.authenticateSession("sess-1"));
            assertNull(auth.getSessionStore().findById("sess-1"));

            // HTTP failure -> deleted and null (fail closed)
            auth.getSessionStore().save(TestSupport.newSession("sess-2", "user-1", "sid-2", "id-2",
                    clock.getSeconds()));
            introspectResponse.set(MockResponse.text(500, "error", "text/plain"));
            assertNull(auth.authenticateSession("sess-2"));
            assertNull(auth.getSessionStore().findById("sess-2"));

            // active must be boolean true, not string "true"
            auth.getSessionStore().save(TestSupport.newSession("sess-3", "user-1", "sid-3", "id-3",
                    clock.getSeconds()));
            introspectResponse.set(MockResponse.json(200, Map.of("active", "true")));
            assertNull(auth.authenticateSession("sess-3"));
            assertNull(auth.getSessionStore().findById("sess-3"));
        }
    }

    @Test
    void verifyBearerTokenValidatesJwtClaimsAndSignature() throws Exception {
        try (TestServer server = new TestServer()) {
            routeAppJwks(server);
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            String valid = bearerToken(config, clock.getSeconds(), "jti-1", "sid-1", "user-1");
            Map<String, Object> claims = auth.verifyBearerToken(valid);
            assertNotNull(claims);
            assertEquals("user-1", claims.get("sub"));
            assertEquals("sid-1", claims.get("sid"));
            assertEquals("openid profile", claims.get("scope"));

            // aud array containing client_id and trailing slash iss accepted.
            Map<String, Object> arrayClaims = bearerClaims(config, clock.getSeconds(), "jti-2", "sid-2", "user-2");
            arrayClaims.put("aud", List.of("other", TestSupport.CLIENT_ID));
            arrayClaims.put("iss", config.getIssuer() + "/");
            String arrayToken = TestSupport.signJwt(TestSupport.jwtHeader("k1", "JWT"), arrayClaims,
                    key1.getPrivate());
            assertNotNull(auth.verifyBearerToken(arrayToken));

            // No nbf is allowed.
            Map<String, Object> noNbf = bearerClaims(config, clock.getSeconds(), "jti-3", "sid-3", "user-3");
            noNbf.remove("nbf");
            assertNotNull(auth.verifyBearerToken(
                    TestSupport.signJwt(TestSupport.jwtHeader("k1", "JWT"), noNbf, key1.getPrivate())));

            List<Map<String, Object>> invalidClaimSets = List.of(
                    withClaim(config, clock, "exp", clock.getSeconds() - 61),
                    withClaim(config, clock, "exp", null),
                    withClaim(config, clock, "nbf", clock.getSeconds() + 61),
                    withClaim(config, clock, "nbf", "not-a-number"),
                    withClaim(config, clock, "iss", "https://other.example/connect/demo-app"),
                    withClaim(config, clock, "aud", "other-client"),
                    withClaim(config, clock, "aud", List.of("a", "b")));
            for (Map<String, Object> claimsSet : invalidClaimSets) {
                String token = TestSupport.signJwt(TestSupport.jwtHeader("k1", "JWT"), claimsSet,
                        key1.getPrivate());
                assertNull(auth.verifyBearerToken(token), "claims should fail: " + claimsSet);
            }
            // Bad signature, unknown kid, non-RS256 alg, malformed tokens.
            assertNull(auth.verifyBearerToken(TestSupport.signJwt(TestSupport.jwtHeader("k1", "JWT"),
                    bearerClaims(config, clock.getSeconds(), "bad-sig", "sid-1", "user-1"), key2.getPrivate())));
            assertNull(auth.verifyBearerToken(TestSupport.signJwt(TestSupport.jwtHeader("other", "JWT"),
                    bearerClaims(config, clock.getSeconds(), "unknown-kid", "sid-1", "user-1"), key1.getPrivate())));
            Map<String, Object> hsHeader = TestSupport.jwtHeader("k1", "JWT");
            hsHeader.put("alg", "HS256");
            assertNull(auth.verifyBearerToken(TestSupport.signJwt(hsHeader,
                    bearerClaims(config, clock.getSeconds(), "alg", "sid-1", "user-1"), key1.getPrivate())));
            assertNull(auth.verifyBearerToken("not-a-jwt"));
            assertNull(auth.verifyBearerToken("a.b.c"));
            assertNull(auth.verifyBearerToken(""));
            assertNull(auth.verifyBearerToken(null));

            // Revocation checks: sid, subject, jti.
            auth.getRevocationStore().markRevokedSid("sid-revoked", 60);
            assertNull(auth.verifyBearerToken(
                    bearerToken(config, clock.getSeconds(), "jti-r1", "sid-revoked", "user-r1")));
            auth.getRevocationStore().markRevokedSubject("user-revoked", 60);
            assertNull(auth.verifyBearerToken(
                    bearerToken(config, clock.getSeconds(), "jti-r2", "sid-r2", "user-revoked")));
            auth.getRevocationStore().markRevokedJti("jti-revoked", 60);
            assertNull(auth.verifyBearerToken(
                    bearerToken(config, clock.getSeconds(), "jti-revoked", "sid-r3", "user-r3")));
            assertNotNull(auth.verifyBearerToken(
                    bearerToken(config, clock.getSeconds(), "jti-ok", "sid-ok", "user-ok")));

            // Revocation TTL expiry using injected clock.
            clock.advanceSeconds(60);
            assertFalse(auth.getRevocationStore().revokedSid("sid-revoked"));
            assertNotNull(auth.verifyBearerToken(
                    bearerToken(config, clock.getSeconds(), "jti-r1", "sid-revoked", "user-r1")));
        }
    }

    private static Map<String, Object> withClaim(Config config, MutableClock clock, String name,
                                                 Object value) {
        Map<String, Object> claims = bearerClaims(config, clock.getSeconds(), "case-" + name,
                "sid-case", "user-case");
        if (value == null) {
            claims.remove(name);
        } else {
            claims.put(name, value);
        }
        return claims;
    }

    @Test
    void verifyBearerTokenHonorsIntrospectionForJwtAndOpaqueTokens() throws Exception {
        try (TestServer server = new TestServer()) {
            routeAppJwks(server);
            AtomicReference<MockResponse> introspectResponse =
                    new AtomicReference<>(MockResponse.json(200, Map.of("active", true, "sub", "user-1")));
            server.route("/connect/demo-app/introspect", req -> introspectResponse.get());
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).introspectionEnabled(true).build();
            Auth auth = TestSupport.auth(config, clock);
            String jwtToken = bearerToken(config, clock.getSeconds(), "jti-i1", "sid-i1", "user-i1");
            assertNotNull(auth.verifyBearerToken(jwtToken));
            assertEquals(1, server.requestsTo("/connect/demo-app/introspect").size());

            introspectResponse.set(MockResponse.json(200, Map.of("active", false)));
            assertNull(auth.verifyBearerToken(jwtToken));

            // Invalid signature should fail before introspection.
            server.clearRequests();
            String badSignature = TestSupport.signJwt(TestSupport.jwtHeader("k1", "JWT"),
                    bearerClaims(config, clock.getSeconds(), "jti-i2", "sid-i2", "user-i2"), key2.getPrivate());
            assertNull(auth.verifyBearerToken(badSignature));
            assertEquals(0, server.requestsTo("/connect/demo-app/introspect").size());

            // Opaque token path.
            introspectResponse.set(MockResponse.json(200, Map.of(
                    "active", true, "sub", "opaque-user", "clientId", TestSupport.CLIENT_ID, "expiresIn", 100)));
            Map<String, Object> opaque = auth.verifyBearerToken("opaque-token-1");
            assertNotNull(opaque);
            assertEquals("opaque-user", opaque.get("sub"));
            assertEquals(TestSupport.CLIENT_ID, opaque.get("clientId"));
            RecordedRequest request = server.requestsTo("/connect/demo-app/introspect").get(0);
            assertEquals("opaque-token-1", UrlCodec.parseForm(request.body).get("token"));
            assertEquals("access_token", UrlCodec.parseForm(request.body).get("token_type_hint"));

            introspectResponse.set(MockResponse.json(200, Map.of("active", false)));
            assertNull(auth.verifyBearerToken("opaque-token-1"));
            introspectResponse.set(MockResponse.json(200, Map.of("sub", "missing-active")));
            assertNull(auth.verifyBearerToken("opaque-token-1"));
            introspectResponse.set(MockResponse.text(503, "nope", "text/plain"));
            assertNull(auth.verifyBearerToken("opaque-token-1"));
            introspectResponse.set(MockResponse.text(200, "not-json", "text/plain"));
            assertNull(auth.verifyBearerToken("opaque-token-1"));

            // Opaque token fails closed when introspection is disabled.
            Config disabledConfig = TestSupport.configBuilder(server).build();
            Auth disabledAuth = TestSupport.auth(disabledConfig, clock);
            server.clearRequests();
            assertNull(disabledAuth.verifyBearerToken("opaque-token-1"));
            assertEquals(0, server.requestsTo("/connect/demo-app/introspect").size());
        }
    }

    @Test
    void handleSessionCheckReflectsLocalSessionAndBearerState() throws Exception {
        try (TestServer server = new TestServer()) {
            routeAppJwks(server);
            AtomicReference<MockResponse> introspectResponse =
                    new AtomicReference<>(MockResponse.json(200, Map.of("active", true)));
            server.route("/connect/demo-app/introspect", req -> introspectResponse.get());
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            auth.getSessionStore().save(TestSupport.newSession("session-1", "user-1", "sid-1",
                    "id-token-1", clock.getSeconds()));
            String bearer = bearerToken(config, clock.getSeconds(), "jti-s1", "sid-b", "user-b");

            HttpResponse valid = auth.handleSessionCheck(
                    Map.of("Cookie", List.of("foo=bar; brainid_session=session-1; other=1")));
            assertEquals(200, valid.getStatus());
            assertEquals("application/json", valid.getHeader("Content-Type"));
            assertEquals("no-store", valid.getHeader("Cache-Control"));
            Map<String, Object> body = TestSupport.jsonObject(valid.getBodyText());
            assertEquals(Boolean.TRUE, body.get("authenticated"));
            assertEquals("user-1", body.get("subject"));
            assertEquals("sid-1", body.get("sid"));
            assertEquals("session-1", body.get("session_id"));

            // Flexible header map (single string values, lower-case header names).
            HttpResponse singleString = auth.handleSessionCheck(
                    Map.of("cookie", "brainid_session=session-1"));
            assertEquals(200, singleString.getStatus());
            assertEquals("session-1", TestSupport.jsonObject(singleString.getBodyText()).get("session_id"));

            // POST is allowed.
            HttpResponse post = auth.handleSessionCheck(Request.builder()
                    .method("POST").header("Cookie", "brainid_session=session-1").build());
            assertEquals(200, post.getStatus());

            // Bearer principal.
            HttpResponse bearerResponse = auth.handleSessionCheck(Map.of("Authorization", "Bearer " + bearer));
            assertEquals(200, bearerResponse.getStatus());
            Map<String, Object> bearerBody = TestSupport.jsonObject(bearerResponse.getBodyText());
            assertEquals(Boolean.TRUE, bearerBody.get("authenticated"));
            assertEquals("user-b", bearerBody.get("subject"));
            assertEquals("sid-b", bearerBody.get("sid"));
            assertTrue(bearerBody.containsKey("session_id"));
            assertNull(bearerBody.get("session_id"));

            // Invalid cookie falls back to a valid bearer token.
            HttpResponse fallback = auth.handleSessionCheck(Map.of(
                    "Cookie", "brainid_session=missing-session",
                    "Authorization", "Bearer " + bearer));
            assertEquals(200, fallback.getStatus());
            assertEquals("user-b", TestSupport.jsonObject(fallback.getBodyText()).get("subject"));

            // Unauthenticated cases.
            HttpResponse none = auth.handleSessionCheck(Map.of());
            assertEquals(401, none.getStatus());
            assertEquals("application/json", none.getHeader("Content-Type"));
            assertEquals("no-store", none.getHeader("Cache-Control"));
            assertEquals(Map.of("authenticated", false), TestSupport.jsonObject(none.getBodyText()));
            assertEquals(401, auth.handleSessionCheck(Map.of("Cookie", "brainid_session=missing")).getStatus());
            assertEquals(401, auth.handleSessionCheck(Map.of("Authorization", "Bearer bad-token")).getStatus());
            HttpResponse methodNotAllowed = auth.handleSessionCheck(
                    Request.builder().method("PUT").header("Cookie", "brainid_session=session-1").build());
            assertEquals(405, methodNotAllowed.getStatus());
            assertEquals("GET, POST", methodNotAllowed.getHeader("Allow"));
            assertEquals("no-store", methodNotAllowed.getHeader("Cache-Control"));
            assertEquals("method_not_allowed",
                    TestSupport.jsonObject(methodNotAllowed.getBodyText()).get("error"));

            // Session removed -> cookie is 401.
            auth.getSessionStore().deleteById("session-1");
            assertEquals(401, auth.handleSessionCheck(Map.of("Cookie", "brainid_session=session-1")).getStatus());

            // Revoked bearer token -> session check returns 401.
            auth.getRevocationStore().markRevokedSid("sid-check-revoked", 60);
            String revokedBearer = bearerToken(config, clock.getSeconds(), "jti-check-revoked",
                    "sid-check-revoked", "user-check");
            assertEquals(401, auth.handleSessionCheck(
                    Map.of("Authorization", "Bearer " + revokedBearer)).getStatus());

            // Revoked sid -> cookie 401.
            auth.getSessionStore().save(TestSupport.newSession("session-2", "user-2", "sid-2",
                    "id-token-2", clock.getSeconds()));
            auth.getRevocationStore().markRevokedSid("sid-2", 60);
            assertEquals(401, auth.handleSessionCheck(Map.of("Cookie", "brainid_session=session-2")).getStatus());
            assertNull(auth.getSessionStore().findById("session-2"));

            // Introspection-enabled inactive -> 401.
            Config introspectConfig = TestSupport.configBuilder(server).introspectionEnabled(true).build();
            Auth introspectAuth = TestSupport.auth(introspectConfig, clock);
            introspectAuth.getSessionStore().save(TestSupport.newSession("session-3", "user-3", "sid-3",
                    "id-token-3", clock.getSeconds()));
            introspectResponse.set(MockResponse.json(200, Map.of("active", true)));
            assertEquals(200, introspectAuth.handleSessionCheck(
                    Map.of("Cookie", "brainid_session=session-3")).getStatus());
            introspectResponse.set(MockResponse.json(200, Map.of("active", false)));
            assertEquals(401, introspectAuth.handleSessionCheck(
                    Map.of("Cookie", "brainid_session=session-3")).getStatus());

            // authenticateCookieOrBearer principal metadata.
            AuthenticatedPrincipal principal = auth.authenticateCookieOrBearer(
                    "brainid_session=missing", "Bearer " + bearer);
            assertNotNull(principal);
            assertEquals("bearer", principal.getAuthType());
            assertNull(principal.getSession());
            auth.getSessionStore().save(TestSupport.newSession("session-4", "user-4", "sid-4",
                    "id-token-4", clock.getSeconds()));
            AuthenticatedPrincipal sessionPrincipal = auth.authenticateCookieOrBearer(
                    "other=1; brainid_session=session-4", null);
            assertNotNull(sessionPrincipal);
            assertEquals("session", sessionPrincipal.getAuthType());
            assertEquals("user-4", sessionPrincipal.getSubject());
            assertEquals("sid-4", sessionPrincipal.getSid());
            assertEquals("session-4", sessionPrincipal.getSessionId());
            assertNotNull(sessionPrincipal.getSession());
        }
    }
}
