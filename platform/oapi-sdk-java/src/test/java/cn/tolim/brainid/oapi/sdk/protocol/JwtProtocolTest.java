package cn.tolim.brainid.oapi.sdk.protocol;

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
import cn.tolim.brainid.oapi.sdk.model.Request;
import cn.tolim.brainid.oapi.sdk.model.Session;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MockResponse;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MutableClock;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.TestServer;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.interfaces.RSAPublicKey;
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
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", config.getJwtIssuer());
        claims.put("aud", TestSupport.APP_CODE);
        claims.put("sub", subject);
        claims.put("iat", now);
        claims.put("exp", now + 3600);
        return claims;
    }

    private static String token(KeyPair keyPair, Map<String, Object> claims) {
        return TestSupport.signJwt(TestSupport.jwtHeader("k1", "JWT"), claims, keyPair.getPrivate());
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
            assertNotNull(withTarget.getState());
            assertFalse(withTarget.getState().isEmpty());

            LoginStartResult plain = auth.startLogin();
            assertEquals(server.baseUrl() + "/connect/demo-app/login", plain.getUrl());
            LoginStartResult unsafe = auth.startLogin("https://evil.example/x");
            assertEquals(server.baseUrl() + "/connect/demo-app/login", unsafe.getUrl());
            LoginStartResult doubleSlash = auth.startLogin("//evil.example/x");
            assertEquals(server.baseUrl() + "/connect/demo-app/login", doubleSlash.getUrl());
            LoginStartResult root = auth.startLogin("/");
            assertTrue(root.getUrl().contains("target_url=%2F"));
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
            String jwt = token(keyPair, claims(config, clock.getSeconds(), "jwt-user"));
            AuthResult result = auth.handleCallback(Map.of(
                    "id_token", jwt,
                    "target_url", "/dashboard?tab=1"));
            Session session = result.getSession();
            assertEquals("/dashboard?tab=1", result.getRedirectAfter());
            assertEquals("jwt-user", session.getSubject());
            assertNull(session.getSid());
            assertEquals(jwt, session.getIdToken());
            assertEquals("", session.getAccessToken());
            assertNull(session.getRefreshToken());
            assertEquals(TestSupport.APP_CODE, session.getClaims().get("aud"));
            assertNotNull(auth.getSessionStore().findById(session.getSessionId()));

            // Missing target_url falls back to "/"; invalid target_url also falls back to "/".
            Map<String, Object> withSid = claims(config, clock.getSeconds(), "jwt-user-sid");
            withSid.put("sid", "jwt-sid-1");
            withSid.put("aud", List.of("other-app", TestSupport.APP_CODE));
            AuthResult sidResult = auth.handleCallback(Map.of("id_token", token(keyPair, withSid)));
            assertEquals("/", sidResult.getRedirectAfter());
            assertEquals("jwt-sid-1", sidResult.getSession().getSid());
            AuthResult unsafeRedirect = auth.handleCallback(Map.of(
                    "id_token", jwt, "target_url", "https://evil.example"));
            assertEquals("/", unsafeRedirect.getRedirectAfter());

            // POST form callback via route (body merged with query).
            HttpResponse postResponse = auth.handleRoute(Request.builder()
                    .method("POST")
                    .path("/auth/callback")
                    .contentType("application/x-www-form-urlencoded")
                    .query(Map.of("target_url", "/from-query"))
                    .body("id_token=" + UrlCodec.encode(jwt) + "&target_url=" + UrlCodec.encode("/from-body"))
                    .build());
            assertEquals(302, postResponse.getStatus());
            assertEquals("/from-body", postResponse.getHeader("Location"));
            assertTrue(postResponse.getHeader("Set-Cookie").startsWith("brainid_session="));
            assertEquals("no-store", postResponse.getHeader("Cache-Control"));
            String sessionId = postResponse.getHeader("Set-Cookie").split(";")[0].split("=")[1];
            assertEquals(200, auth.handleSessionCheck(
                    Map.of("Cookie", "brainid_session=" + sessionId)).getStatus());

            // GET query callback through route.
            HttpResponse getResponse = auth.handleRoute(Request.builder()
                    .method("GET")
                    .path("/auth/callback")
                    .query(Map.of("id_token", jwt, "target_url", "/get-target"))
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

            String jwtForLocalLogout = token(keyPair, claims(config, clock.getSeconds(), "local-jwt-user"));
            Session localSession = auth.handleCallback(Map.of("id_token", jwtForLocalLogout)).getSession();
            HttpResponse localLogout = auth.handleLocalLogout(localSession.getSessionId());
            assertEquals(302, localLogout.getStatus());
            assertEquals(server.baseUrl() + "/connect/logout", localLogout.getHeader("Location"));
            assertTrue(localLogout.getHeader("Set-Cookie").startsWith("brainid_session=; Path=/; Max-Age=0"));
            assertNull(auth.getSessionStore().findById(localSession.getSessionId()));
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
            for (Map<String, Object> claims : badClaimSets) {
                String jwt = token(keyPair, claims);
                assertThrows(InvalidToken.class, () -> auth.handleCallback(Map.of("id_token", jwt)),
                        String.valueOf(claims));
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
            Map<String, Object> tolerant = claims(config, clock.getSeconds(), "u");
            tolerant.remove("iat");
            tolerant.put("iss", config.getJwtIssuer() + "/");
            tolerant.put("aud", List.of("x", TestSupport.APP_CODE));
            assertNotNull(auth.handleCallback(Map.of("id_token", token(keyPair, tolerant))).getSession());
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
            String jwt = token(keyPair, claims(jwkConfig, clock.getSeconds(), "jwk-user"));
            assertEquals("jwk-user", new Auth(jwkConfig, clock)
                    .handleCallback(Map.of("id_token", jwt)).getSession().getSubject());

            Assumptions.assumeTrue(TestSupport.fixturesAvailable(),
                    "shared SAML fixtures are required for certificate PEM test");
            String certPem = TestSupport.readFixture("saml-test-cert.pem");
            String keyPem = TestSupport.readFixture("saml-test-key.pem");
            PrivateKey fixturePrivateKey = PemSupport.parseRsaPrivateKey(keyPem);
            Config certConfig = TestSupport.configBuilder(server)
                    .protocol("jwt").jwtPublicKey(certPem).build();
            Map<String, Object> certClaims = new LinkedHashMap<>();
            certClaims.put("iss", certConfig.getJwtIssuer());
            certClaims.put("aud", TestSupport.APP_CODE);
            certClaims.put("sub", "cert-user");
            certClaims.put("iat", clock.getSeconds());
            certClaims.put("exp", clock.getSeconds() + 3600);
            String certJwt = TestSupport.signJwt(TestSupport.jwtHeader("fixture", "JWT"),
                    certClaims, fixturePrivateKey);
            assertEquals("cert-user", new Auth(certConfig, clock)
                    .handleCallback(Map.of("id_token", certJwt)).getSession().getSubject());
        }
    }
}
