package cn.tolim.brainid.oapi.sdk.protocol;

import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cn.tolim.brainid.oapi.sdk.auth.Auth;
import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.crypto.Json;
import cn.tolim.brainid.oapi.sdk.crypto.PemSupport;
import cn.tolim.brainid.oapi.sdk.crypto.UrlCodec;
import cn.tolim.brainid.oapi.sdk.error.ConfigError;
import cn.tolim.brainid.oapi.sdk.error.InvalidRequest;
import cn.tolim.brainid.oapi.sdk.error.InvalidToken;
import cn.tolim.brainid.oapi.sdk.model.AuthResult;
import cn.tolim.brainid.oapi.sdk.model.HttpResponse;
import cn.tolim.brainid.oapi.sdk.model.LoginStartResult;
import cn.tolim.brainid.oapi.sdk.model.PendingLogin;
import cn.tolim.brainid.oapi.sdk.model.Request;
import cn.tolim.brainid.oapi.sdk.model.Session;
import cn.tolim.brainid.oapi.sdk.store.InMemoryPendingLoginStore;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MockResponse;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MutableClock;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.TestServer;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

class JwtProtocolTest {
    private static String publicKeyPem(KeyPair keyPair) {
        String encoded = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(keyPair.getPublic().getEncoded());
        return "-----BEGIN PUBLIC KEY-----\n" + encoded + "\n-----END PUBLIC KEY-----\n";
    }

    private static Map<String, Object> claims(Config config, long now, String subject) {
        return claims(config, now, subject, null, "jti-" + subject);
    }

    private static Map<String, Object> claims(Config config, long now, String subject,
                                              String nonce, String jti) {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", config.getJwtIssuer());
        claims.put("aud", TestSupport.APP_CODE);
        claims.put("sub", subject);
        claims.put("iat", now);
        claims.put("exp", now + 3600);
        if (jti != null) {
            claims.put("jti", jti);
        }
        if (nonce != null) {
            claims.put("nonce", nonce);
        }
        return claims;
    }

    private static String token(KeyPair keyPair, Map<String, Object> claims) {
        return TestSupport.signJwt(TestSupport.jwtHeader("k1", "JWT"), claims, keyPair.getPrivate());
    }

    private static PendingLogin pendingFor(Auth auth, LoginStartResult start) {
        InMemoryPendingLoginStore store = (InMemoryPendingLoginStore) auth.getPendingLoginStore();
        PendingLogin pending = store.peek(start.getState());
        assertNotNull(pending);
        return pending;
    }

    @Test
    void jwtPublicKeyIsRequiredAndValidated() {
        ConfigError missing = assertThrows(ConfigError.class,
                () -> TestSupport.configBuilder("https://auth.example.com").protocol("jwt").build());
        assertTrue(missing.getMessage().contains("jwt_public_key"));
        assertThrows(ConfigError.class,
                () -> TestSupport.configBuilder("https://auth.example.com")
                        .protocol("jwt").jwtPublicKey("not-a-key").build());
        KeyPair keyPair = TestSupport.rsaKeyPair();
        Config withPem = TestSupport.configBuilder("https://auth.example.com")
                .protocol("JWT").jwtPublicKey(publicKeyPem(keyPair)).build();
        assertEquals("JWT", withPem.getProtocol().name());
        Config withJwk = TestSupport.configBuilder("https://auth.example.com")
                .protocol("jwt").jwtPublicKey(Json.stringify(TestSupport.jwk("k1", keyPair.getPublic()))).build();
        assertNotNull(withJwk.getJwtPublicKey());
    }

    @Test
    void startLoginBuildsTargetUrlOnlyForSafeRelativePaths() throws Exception {
        try (TestServer server = new TestServer()) {
            KeyPair keyPair = TestSupport.rsaKeyPair();
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server)
                    .protocol("jwt").jwtPublicKey(publicKeyPem(keyPair)).build();
            Auth auth = TestSupport.auth(config, clock);
            LoginStartResult withTarget = auth.startLogin("/app?x=1");
            assertTrue(withTarget.getUrl().startsWith(server.baseUrl() + "/connect/demo-app/login?"));
            Map<String, String> query = UrlCodec.parseForm(URI.create(withTarget.getUrl()).getRawQuery());
            assertEquals("/app?x=1", query.get("target_url"));
            assertNotNull(query.get("nonce"));
            assertFalse(query.get("nonce").isEmpty());
            assertNotNull(withTarget.getState());
            assertFalse(withTarget.getState().isEmpty());

            LoginStartResult plain = auth.startLogin();
            Map<String, String> plainQuery = UrlCodec.parseForm(URI.create(plain.getUrl()).getRawQuery());
            assertNotNull(plainQuery.get("nonce"));
            assertNull(plainQuery.get("target_url"));
            for (String unsafe : List.of("https://evil.example/x", "//evil.example/x")) {
                LoginStartResult result = auth.startLogin(unsafe);
                Map<String, String> unsafeQuery = UrlCodec.parseForm(URI.create(result.getUrl()).getRawQuery());
                assertNotNull(unsafeQuery.get("nonce"));
                assertNull(unsafeQuery.get("target_url"), unsafe);
            }
            LoginStartResult root = auth.startLogin("/");
            assertTrue(root.getUrl().contains("target_url=%2F"));
            assertTrue(root.getUrl().contains("nonce="));
        }
    }

    @Test
    void callbackAcceptsQueryAndPostFormAndCreatesSession() throws Exception {
        try (TestServer server = new TestServer()) {
            KeyPair keyPair = TestSupport.rsaKeyPair();
            server.route("/connect/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", keyPair.getPublic())));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server)
                    .protocol("jwt").jwtPublicKey(publicKeyPem(keyPair)).build();
            Auth auth = TestSupport.auth(config, clock);
            LoginStartResult start = auth.startLogin();
            PendingLogin pending = pendingFor(auth, start);
            Map<String, Object> claims = claims(config, clock.getSeconds(), "jwt-user",
                    pending.getNonce(), "jti-jwt-1");
            String jwt = token(keyPair, claims);
            AuthResult result = auth.handleCallback(Map.of(
                    "id_token", jwt,
                    "target_url", "/dashboard?tab=1"), start.getState());
            Session session = result.getSession();
            assertEquals("/dashboard?tab=1", result.getRedirectAfter());
            assertEquals("jwt-user", session.getSubject());
            assertNull(session.getSid());
            assertEquals(jwt, session.getIdToken());
            assertEquals("", session.getAccessToken());
            assertNull(session.getRefreshToken());
            assertEquals(TestSupport.APP_CODE, session.getClaims().get("aud"));
            assertNotNull(auth.getSessionStore().findById(session.getSessionId()));

            // Missing target_url falls back to "/"; sid is stored; aud array accepted.
            LoginStartResult start2 = auth.startLogin();
            PendingLogin pending2 = pendingFor(auth, start2);
            Map<String, Object> withSid = claims(config, clock.getSeconds(), "jwt-user-sid",
                    pending2.getNonce(), "jti-jwt-2");
            withSid.put("sid", "jwt-sid-1");
            withSid.put("aud", List.of("other-app", TestSupport.APP_CODE));
            AuthResult sidResult = auth.handleCallback(
                    Map.of("id_token", token(keyPair, withSid)), start2.getState());
            assertEquals("/", sidResult.getRedirectAfter());
            assertEquals("jwt-sid-1", sidResult.getSession().getSid());

            // Invalid target_url sanitizes to "/".
            LoginStartResult start3 = auth.startLogin();
            PendingLogin pending3 = pendingFor(auth, start3);
            Map<String, Object> unsafeClaims = claims(config, clock.getSeconds(), "jwt-user-3",
                    pending3.getNonce(), "jti-jwt-3");
            AuthResult unsafeRedirect = auth.handleCallback(Map.of(
                    "id_token", token(keyPair, unsafeClaims),
                    "target_url", "https://evil.example"), start3.getState());
            assertEquals("/", unsafeRedirect.getRedirectAfter());

            // POST form callback via route (state cookie required).
            LoginStartResult routeStart = auth.startLogin();
            PendingLogin routePending = pendingFor(auth, routeStart);
            String routeJwt = token(keyPair, claims(config, clock.getSeconds(), "jwt-user",
                    routePending.getNonce(), "jti-route-post"));
            HttpResponse postResponse = auth.handleRoute(Request.builder()
                    .method("POST")
                    .path("/auth/callback")
                    .contentType("application/x-www-form-urlencoded")
                    .headers(Map.of("Cookie", "brainid_login_state=" + routeStart.getState()))
                    .query(Map.of("target_url", "/from-query"))
                    .body("id_token=" + UrlCodec.encode(routeJwt) + "&target_url=" + UrlCodec.encode("/from-body"))
                    .build());
            assertEquals(302, postResponse.getStatus());
            assertEquals("/from-body", postResponse.getHeader("Location"));
            assertTrue(postResponse.getHeader("Set-Cookie").startsWith("brainid_session="));
            assertEquals("no-store", postResponse.getHeader("Cache-Control"));
            String sessionId = postResponse.getHeader("Set-Cookie").split(";")[0].split("=")[1];
            assertEquals(200, auth.handleSessionCheck(
                    Map.of("Cookie", "brainid_session=" + sessionId)).getStatus());

            // GET query callback through route.
            LoginStartResult getStart = auth.startLogin();
            PendingLogin getPending = pendingFor(auth, getStart);
            String getJwt = token(keyPair, claims(config, clock.getSeconds(), "jwt-user-get",
                    getPending.getNonce(), "jti-route-get"));
            HttpResponse getResponse = auth.handleRoute(Request.builder()
                    .method("GET")
                    .path("/auth/callback")
                    .headers(Map.of("Cookie", "brainid_login_state=" + getStart.getState()))
                    .query(Map.of("id_token", getJwt, "target_url", "/get-target"))
                    .build());
            assertEquals(302, getResponse.getStatus());
            assertEquals("/get-target", getResponse.getHeader("Location"));

            // Logout notification by sub removes JWT session; local logout redirects to unified logout.
            List<Object> aud = List.of(TestSupport.CLIENT_ID);
            Map<String, Object> logoutClaims = new LinkedHashMap<>();
            logoutClaims.put("iss", config.getIssuer());
            logoutClaims.put("aud", aud);
            logoutClaims.put("iat", clock.getSeconds());
            logoutClaims.put("jti", "jwt-logout-jti");
            logoutClaims.put("sub", "jwt-user");
            logoutClaims.put("events", TestSupport.backchannelEvents());
            String logoutToken = TestSupport.logoutToken(keyPair.getPrivate(), "k1", logoutClaims);
            HttpResponse notification = auth.handleLogoutNotification(Request.builder()
                    .method("POST").contentType("application/jwt").body(logoutToken).build());
            assertEquals(200, notification.getStatus());
            assertEquals(401, auth.handleSessionCheck(
                    Map.of("Cookie", "brainid_session=" + sessionId)).getStatus());

            LoginStartResult localStart = auth.startLogin();
            PendingLogin localPending = pendingFor(auth, localStart);
            String jwtForLocalLogout = token(keyPair, claims(config, clock.getSeconds(),
                    "local-jwt-user", localPending.getNonce(), "jti-local"));
            Session localSession = auth.handleCallback(
                    Map.of("id_token", jwtForLocalLogout), localStart.getState()).getSession();
            HttpResponse localLogout = auth.handleLocalLogout(localSession.getSessionId());
            assertEquals(302, localLogout.getStatus());
            assertEquals(server.baseUrl() + "/connect/logout", localLogout.getHeader("Location"));
            assertTrue(localLogout.getHeader("Set-Cookie").startsWith("brainid_session=; Path=/; Max-Age=0"));
            assertNull(auth.getSessionStore().findById(localSession.getSessionId()));
        }
    }

    @Test
    void callbackRequiresBrowserStateCookieNonceAndReplayProtection() throws Exception {
        try (TestServer server = new TestServer()) {
            KeyPair keyPair = TestSupport.rsaKeyPair();
            server.route("/connect/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", keyPair.getPublic())));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server)
                    .protocol("jwt").jwtPublicKey(publicKeyPem(keyPair)).build();
            Auth auth = TestSupport.auth(config, clock);

            LoginStartResult start = auth.startLogin();
            PendingLogin pending = pendingFor(auth, start);
            String jwt = token(keyPair, claims(config, clock.getSeconds(), "bound-user",
                    pending.getNonce(), "jti-bind"));

            // Cross-browser callback: missing or wrong state cookie is rejected.
            assertThrows(InvalidRequest.class,
                    () -> auth.handleCallback(Map.of("id_token", jwt)));
            assertThrows(InvalidRequest.class,
                    () -> auth.handleCallback(Map.of("id_token", jwt), "attacker-cookie"));

            // Nonce mismatch is rejected.
            LoginStartResult start2 = auth.startLogin();
            PendingLogin pending2 = pendingFor(auth, start2);
            String badNonce = token(keyPair, claims(config, clock.getSeconds(), "bound-user",
                    "wrong-nonce", "jti-bind-nonce"));
            assertThrows(InvalidToken.class,
                    () -> auth.handleCallback(Map.of("id_token", badNonce), start2.getState()));

            // Valid callback consumes pending and marks jti; replay of the same jti is rejected.
            LoginStartResult start3 = auth.startLogin();
            PendingLogin pending3 = pendingFor(auth, start3);
            String validJwt = token(keyPair, claims(config, clock.getSeconds(), "bound-user",
                    pending3.getNonce(), "jti-replay"));
            AuthResult ok = auth.handleCallback(Map.of("id_token", validJwt), start3.getState());
            assertEquals("bound-user", ok.getSession().getSubject());
            LoginStartResult start4 = auth.startLogin();
            PendingLogin pending4 = pendingFor(auth, start4);
            String replayJwt = token(keyPair, claims(config, clock.getSeconds(), "bound-user",
                    pending4.getNonce(), "jti-replay"));
            assertThrows(InvalidToken.class,
                    () -> auth.handleCallback(Map.of("id_token", replayJwt), start4.getState()));

            // Unsolicited (IdP-initiated) tokens are rejected unless explicitly opted in.
            String unsolicited = token(keyPair, claims(config, clock.getSeconds(), "portal-user",
                    null, "jti-unsolicited"));
            assertThrows(InvalidRequest.class,
                    () -> auth.handleCallback(Map.of("id_token", unsolicited)));
            Config optInConfig = TestSupport.configBuilder(server)
                    .protocol("jwt").jwtPublicKey(publicKeyPem(keyPair))
                    .jwtAllowUnsolicited(true).build();
            Auth optIn = TestSupport.auth(optInConfig, clock);
            assertEquals("portal-user",
                    optIn.handleCallback(Map.of("id_token", unsolicited)).getSession().getSubject());
            assertThrows(InvalidToken.class,
                    () -> optIn.handleCallback(Map.of("id_token", unsolicited)));
        }
    }

    @Test
    void callbackRejectsInvalidTokensAndClaims() throws Exception {
        try (TestServer server = new TestServer()) {
            KeyPair keyPair = TestSupport.rsaKeyPair();
            KeyPair otherKey = TestSupport.rsaKeyPair();
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server)
                    .protocol("jwt").jwtPublicKey(publicKeyPem(keyPair)).build();
            Auth auth = TestSupport.auth(config, clock);
            assertThrows(InvalidRequest.class, () -> auth.handleCallback(Map.of()));
            assertThrows(InvalidRequest.class, () -> auth.handleCallback(Map.of("id_token", "   ")));
            assertThrows(InvalidToken.class, () -> auth.handleCallback(Map.of("id_token", "abc")));
            assertThrows(InvalidToken.class, () -> auth.handleCallback(Map.of("id_token", "a.b.c")));

            List<Map<String, Object>> badClaimSets = new ArrayList<>();
            Map<String, Object> wrongIss = claims(config, clock.getSeconds(), "u");
            wrongIss.put("iss", "https://other.example/connect/demo-app/jwt/sso");
            badClaimSets.add(wrongIss);
            Map<String, Object> wrongAud = claims(config, clock.getSeconds(), "u");
            wrongAud.put("aud", TestSupport.CLIENT_ID);
            badClaimSets.add(wrongAud);
            Map<String, Object> wrongAudArray = claims(config, clock.getSeconds(), "u");
            wrongAudArray.put("aud", List.of("other", TestSupport.CLIENT_ID));
            badClaimSets.add(wrongAudArray);
            Map<String, Object> expired = claims(config, clock.getSeconds(), "u");
            expired.put("exp", clock.getSeconds() - 61);
            badClaimSets.add(expired);
            Map<String, Object> missingExp = claims(config, clock.getSeconds(), "u");
            missingExp.remove("exp");
            badClaimSets.add(missingExp);
            Map<String, Object> futureIat = claims(config, clock.getSeconds(), "u");
            futureIat.put("iat", clock.getSeconds() + 61);
            badClaimSets.add(futureIat);
            Map<String, Object> missingSub = claims(config, clock.getSeconds(), "u");
            missingSub.remove("sub");
            badClaimSets.add(missingSub);
            Map<String, Object> emptySub = claims(config, clock.getSeconds(), "");
            badClaimSets.add(emptySub);
            Map<String, Object> missingJti = claims(config, clock.getSeconds(), "u");
            missingJti.remove("jti");
            badClaimSets.add(missingJti);
            for (Map<String, Object> badClaims : badClaimSets) {
                String jwt = token(keyPair, badClaims);
                assertThrows(InvalidToken.class, () -> auth.handleCallback(Map.of("id_token", jwt)),
                        String.valueOf(badClaims));
            }

            String validClaims = token(keyPair, claims(config, clock.getSeconds(), "u"));
            // Bad signature.
            String badSig = TestSupport.signJwt(TestSupport.jwtHeader("k1", "JWT"),
                    claims(config, clock.getSeconds(), "u"), otherKey.getPrivate());
            assertThrows(InvalidToken.class, () -> auth.handleCallback(Map.of("id_token", badSig)));
            // Wrong algorithms.
            Map<String, Object> hsHeader = TestSupport.jwtHeader("k1", "JWT");
            hsHeader.put("alg", "HS256");
            String hsToken = TestSupport.signJwt(hsHeader, claims(config, clock.getSeconds(), "u"),
                    keyPair.getPrivate());
            assertThrows(InvalidToken.class, () -> auth.handleCallback(Map.of("id_token", hsToken)));
            Map<String, Object> noneHeader = TestSupport.jwtHeader("k1", "JWT");
            noneHeader.put("alg", "none");
            String noneToken = TestSupport.signJwt(noneHeader, claims(config, clock.getSeconds(), "u"),
                    keyPair.getPrivate());
            assertThrows(InvalidToken.class, () -> auth.handleCallback(Map.of("id_token", noneToken)));
            Map<String, Object> rs512Header = TestSupport.jwtHeader("k1", "JWT");
            rs512Header.put("alg", "RS512");
            String rs512Token = TestSupport.signJwt(rs512Header, claims(config, clock.getSeconds(), "u"),
                    keyPair.getPrivate());
            assertThrows(InvalidToken.class, () -> auth.handleCallback(Map.of("id_token", rs512Token)));

            // Missing iat and trailing slash iss are accepted; aud array containing app_code accepted.
            LoginStartResult tolerantStart = auth.startLogin();
            PendingLogin tolerantPending = pendingFor(auth, tolerantStart);
            Map<String, Object> tolerant = claims(config, clock.getSeconds(), "u",
                    tolerantPending.getNonce(), "jti-tolerant");
            tolerant.remove("iat");
            tolerant.put("iss", config.getJwtIssuer() + "/");
            tolerant.put("aud", List.of("x", TestSupport.APP_CODE));
            assertNotNull(auth.handleCallback(
                    Map.of("id_token", token(keyPair, tolerant)),
                    tolerantStart.getState()).getSession());
            assertNotNull(validClaims);
        }
    }

    @Test
    void jwtPublicKeySupportsJwkJsonAndCertificatePem() throws Exception {
        try (TestServer server = new TestServer()) {
            KeyPair keyPair = TestSupport.rsaKeyPair();
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config jwkConfig = TestSupport.configBuilder(server)
                    .protocol("jwt")
                    .jwtPublicKey(Json.stringify(TestSupport.jwk("k1", keyPair.getPublic())))
                    .build();
            Auth jwkAuth = new Auth(jwkConfig, clock);
            LoginStartResult jwkStart = jwkAuth.startLogin();
            PendingLogin jwkPending = pendingFor(jwkAuth, jwkStart);
            String jwt = token(keyPair, claims(jwkConfig, clock.getSeconds(), "jwk-user",
                    jwkPending.getNonce(), "jti-jwk"));
            assertEquals("jwk-user", jwkAuth.handleCallback(
                    Map.of("id_token", jwt), jwkStart.getState()).getSession().getSubject());

            Assumptions.assumeTrue(TestSupport.fixturesAvailable(),
                    "shared SAML fixtures are required for certificate PEM test");
            String certPem = TestSupport.readFixture("saml-test-cert.pem");
            String keyPem = TestSupport.readFixture("saml-test-key.pem");
            PrivateKey fixturePrivateKey = PemSupport.parseRsaPrivateKey(keyPem);
            Config certConfig = TestSupport.configBuilder(server)
                    .protocol("jwt").jwtPublicKey(certPem).build();
            Auth certAuth = new Auth(certConfig, clock);
            LoginStartResult certStart = certAuth.startLogin();
            PendingLogin certPending = pendingFor(certAuth, certStart);
            Map<String, Object> certClaims = new LinkedHashMap<>();
            certClaims.put("iss", certConfig.getJwtIssuer());
            certClaims.put("aud", TestSupport.APP_CODE);
            certClaims.put("sub", "cert-user");
            certClaims.put("iat", clock.getSeconds());
            certClaims.put("exp", clock.getSeconds() + 3600);
            certClaims.put("jti", "jti-cert");
            certClaims.put("nonce", certPending.getNonce());
            String certJwt = TestSupport.signJwt(TestSupport.jwtHeader("fixture", "JWT"),
                    certClaims, fixturePrivateKey);
            assertEquals("cert-user", certAuth.handleCallback(
                    Map.of("id_token", certJwt), certStart.getState()).getSession().getSubject());
        }
    }
}
