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
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.RecordedRequest;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.TestServer;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

import cn.tolim.brainid.oapi.sdk.auth.Auth;
import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.crypto.UrlCodec;
import cn.tolim.brainid.oapi.sdk.error.InvalidRequest;
import cn.tolim.brainid.oapi.sdk.error.InvalidToken;
import cn.tolim.brainid.oapi.sdk.error.TokenExchangeError;
import cn.tolim.brainid.oapi.sdk.model.AuthResult;
import cn.tolim.brainid.oapi.sdk.model.LoginStartResult;
import cn.tolim.brainid.oapi.sdk.model.PendingLogin;
import cn.tolim.brainid.oapi.sdk.model.Session;
import cn.tolim.brainid.oapi.sdk.store.InMemoryPendingLoginStore;
import cn.tolim.brainid.oapi.sdk.store.PendingLoginStore;

class LoginFlowTest {
    private static final class CapturingPendingStore implements PendingLoginStore {
        private final InMemoryPendingLoginStore delegate;
        private volatile PendingLogin last;

        CapturingPendingStore(MutableClock clock) {
            this.delegate = new InMemoryPendingLoginStore(clock);
        }

        @Override
        public void save(PendingLogin pendingLogin) {
            last = pendingLogin;
            delegate.save(pendingLogin);
        }

        @Override
        public PendingLogin consume(String state) {
            return delegate.consume(state);
        }
    }

    private static AuthResult callback(Auth auth, Map<String, String> params) {
        return auth.handleCallback(params, params.get("state"));
    }

    private static Map<String, String> queryParams(String url) {
        return UrlCodec.parseForm(URI.create(url).getRawQuery());
    }

    @Test
    void startLoginBuildsAuthorizationUrlWithPkceAndState() throws Exception {
        MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
        Config config = TestSupport.configBuilder("https://auth.example.com").build();
        CapturingPendingStore pendingStore = new CapturingPendingStore(clock);
        Auth auth = Auth.builder(config)
                .pendingLoginStore(pendingStore)
                .clock(clock)
                .build();
        LoginStartResult start = auth.startLogin("/dashboard?x=1");
        assertNotNull(start.getUrl());
        assertNotNull(start.getState());
        URI uri = URI.create(start.getUrl());
        assertEquals("https://auth.example.com/connect/demo-app/authorize",
                uri.getScheme() + "://" + uri.getHost() + uri.getPath());
        Map<String, String> params = queryParams(start.getUrl());
        assertEquals("code", params.get("response_type"));
        assertEquals(TestSupport.CLIENT_ID, params.get("client_id"));
        assertEquals(TestSupport.REDIRECT_URI, params.get("redirect_uri"));
        assertEquals("openid profile email phone", params.get("scope"));
        assertEquals(start.getState(), params.get("state"));
        assertEquals("S256", params.get("code_challenge_method"));
        PendingLogin pending = pendingStore.last;
        assertNotNull(pending);
        assertEquals(params.get("state"), pending.getState());
        assertEquals(params.get("nonce"), pending.getNonce());
        assertEquals("/dashboard?x=1", pending.getRedirectAfter());
        assertEquals(clock.getSeconds(), pending.getCreatedAt());
        assertEquals(clock.getSeconds() + 600, pending.getExpiresAt());
        String verifier = pending.getCodeVerifier();
        assertTrue(verifier.length() >= 43 && verifier.length() <= 128);
        assertTrue(verifier.matches("[A-Za-z0-9\\-._~]+"));
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(verifier.getBytes(StandardCharsets.US_ASCII));
        String expectedChallenge = Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        assertEquals(expectedChallenge, params.get("code_challenge"));
        assertNotNull(params.get("nonce"));
        assertTrue(params.get("nonce").length() >= 32);
    }

    @Test
    void startLoginDefaultsRedirectAndSanitizesUnsafeValues() {
        MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
        Config config = TestSupport.configBuilder("https://auth.example.com").build();
        CapturingPendingStore pendingStore = new CapturingPendingStore(clock);
        Auth auth = Auth.builder(config)
                .pendingLoginStore(pendingStore)
                .clock(clock)
                .build();
        auth.startLogin();
        assertEquals("/", pendingStore.last.getRedirectAfter());
        for (String unsafe : List.of("", "https://evil.example/x", "//evil.example/x", "/\\evil.example",
                "javascript:alert(1)", "relative/path", " /spaces", "/bad\r\nHeader: x", "/a://b")) {
            auth.startLogin(unsafe);
            assertEquals("/", pendingStore.last.getRedirectAfter(), "unsafe: " + unsafe);
        }
        for (String safe : List.of("/", "/home", "/a/b?x=1&y=2", "/settings#tab")) {
            auth.startLogin(safe);
            assertEquals(safe, pendingStore.last.getRedirectAfter(), "safe: " + safe);
        }
    }

    @Test
    void pendingStateIsOneTimeUseAndExpires() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            LoginStartResult start = auth.startLogin("/x");
            PendingLogin first = auth.getPendingLoginStore().consume(start.getState());
            assertNotNull(first);
            assertNull(auth.getPendingLoginStore().consume(start.getState()));

            LoginStartResult expired = auth.startLogin("/y");
            clock.advanceSeconds(601);
            assertNull(auth.getPendingLoginStore().consume(expired.getState()));
            InvalidRequest ex = assertThrows(InvalidRequest.class,
                    () -> callback(auth, Map.of("code", "c", "state", expired.getState())));
            assertTrue(ex.getMessage().contains("state"));
        }
    }

    @Test
    void handleCallbackSuccessCreatesLocalSession() throws Exception {
        try (TestServer server = new TestServer()) {
            KeyPair keyPair = TestSupport.rsaKeyPair();
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            server.route("/connect/demo-app/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", keyPair.getPublic())));
            AtomicReference<PendingLogin> pendingRef = new AtomicReference<>();
            Config config = TestSupport.configBuilder(server).build();
            CapturingPendingStore pendingStore = new CapturingPendingStore(clock);
            Auth auth = Auth.builder(config)
                    .pendingLoginStore(pendingStore)
                    .clock(clock)
                    .build();
            AtomicReference<RecordedRequest> tokenRequestRef = new AtomicReference<>();
            server.route("/connect/demo-app/token", request -> {
                tokenRequestRef.set(request);
                PendingLogin pending = pendingRef.get();
                Map<String, Object> claims = new LinkedHashMap<>();
                claims.put("iss", config.getIssuer());
                claims.put("aud", List.of("other-client", TestSupport.CLIENT_ID));
                claims.put("sub", "user-1");
                claims.put("sid", "sid-1");
                claims.put("nonce", pending.getNonce());
                claims.put("iat", clock.getSeconds());
                claims.put("exp", clock.getSeconds() + 3600);
                claims.put("preferred_username", "alice");
                String idToken = TestSupport.idToken(keyPair.getPrivate(), "k1", claims);
                Map<String, Object> response = new LinkedHashMap<>();
                response.put("id_token", idToken);
                response.put("access_token", "access-1");
                response.put("refresh_token", "refresh-1");
                response.put("expires_in", 1800);
                response.put("token_type", "Bearer");
                return MockResponse.json(200, response);
            });
            LoginStartResult start = auth.startLogin("/dashboard?tab=1");
            PendingLogin pending = pendingStore.last;
            pendingRef.set(pending);
            AuthResult result = callback(auth, Map.of("code", "auth-code-1", "state", start.getState()));
            Session session = result.getSession();
            assertEquals("/dashboard?tab=1", result.getRedirectAfter());
            assertTrue(session.getSessionId().matches(
                    "[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}"));
            assertEquals("user-1", session.getSubject());
            assertEquals("sid-1", session.getSid());
            assertEquals("access-1", session.getAccessToken());
            assertEquals("refresh-1", session.getRefreshToken());
            assertEquals("alice", session.getClaims().get("preferred_username"));
            assertEquals(clock.getSeconds(), session.getCreatedAt());
            assertEquals(clock.getSeconds(), session.getLastAccessedAt());
            assertEquals(clock.getSeconds() + 18000, session.getExpiresAt());
            assertNotNull(session.getIdToken());
            assertNotNull(auth.getSessionStore().findById(session.getSessionId()));

            RecordedRequest tokenRequest = tokenRequestRef.get();
            assertNotNull(tokenRequest);
            assertEquals("POST", tokenRequest.method);
            String expectedBasic = Base64.getEncoder().encodeToString(
                    (TestSupport.CLIENT_ID + ":" + TestSupport.CLIENT_SECRET).getBytes(StandardCharsets.UTF_8));
            assertEquals("Basic " + expectedBasic, tokenRequest.header("Authorization"));
            assertTrue(tokenRequest.header("Content-Type").startsWith("application/x-www-form-urlencoded"));
            assertEquals("application/json", tokenRequest.header("Accept"));
            Map<String, String> form = UrlCodec.parseForm(tokenRequest.body);
            assertEquals("authorization_code", form.get("grant_type"));
            assertEquals("auth-code-1", form.get("code"));
            assertEquals(TestSupport.REDIRECT_URI, form.get("redirect_uri"));
            assertEquals(pending.getCodeVerifier(), form.get("code_verifier"));

            // Second use of the same state must fail without calling token endpoint again.
            InvalidRequest reuse = assertThrows(InvalidRequest.class,
                    () -> callback(auth, Map.of("code", "auth-code-1", "state", start.getState())));
            assertTrue(reuse.getMessage().contains("state"));
            assertEquals(1, server.requestsTo("/connect/demo-app/token").size());
        }
    }

    @Test
    void callbackAcceptsEmptyAccessTokenAndDefaultExpiry() throws Exception {
        try (TestServer server = new TestServer()) {
            KeyPair keyPair = TestSupport.rsaKeyPair();
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            server.route("/connect/demo-app/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", keyPair.getPublic())));
            Config config = TestSupport.configBuilder(server).build();
            CapturingPendingStore pendingStore = new CapturingPendingStore(clock);
            Auth auth = Auth.builder(config)
                    .pendingLoginStore(pendingStore)
                    .clock(clock)
                    .build();
            server.route("/connect/demo-app/token", request -> {
                PendingLogin pending = pendingStore.last;
                Map<String, Object> claims = TestSupport.idTokenClaims(pending.getNonce(), clock.getSeconds());
                claims.put("iss", config.getIssuer() + "/");
                claims.put("aud", TestSupport.CLIENT_ID);
                Map<String, Object> response = new LinkedHashMap<>();
                response.put("id_token", TestSupport.idToken(keyPair.getPrivate(), "k1", claims));
                return MockResponse.json(200, response);
            });
            LoginStartResult start = auth.startLogin();
            AuthResult result = callback(auth, Map.of("code", "c", "state", start.getState()));
            assertEquals("", result.getSession().getAccessToken());
            assertNull(result.getSession().getRefreshToken());
            assertEquals("/", result.getRedirectAfter());
        }
    }

    @Test
    void handleCallbackRejectsInvalidRequestsAndTokenExchangeErrors() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            InvalidRequest error = assertThrows(InvalidRequest.class,
                    () -> callback(auth, Map.of("error", "access_denied",
                            "error_description", "user cancelled", "state", "x")));
            assertTrue(error.getMessage().contains("access_denied"));
            assertThrows(InvalidRequest.class, () -> callback(auth, Map.of("state", "x")));
            assertThrows(InvalidRequest.class, () -> callback(auth, Map.of("code", "c")));
            assertThrows(InvalidRequest.class,
                    () -> callback(auth, Map.of("code", "c", "state", "unknown")));

            server.route("/connect/demo-app/token", request -> MockResponse.json(400,
                    Map.of("error", "invalid_grant", "error_description", "authorization code expired")));
            LoginStartResult start = auth.startLogin();
            TokenExchangeError tokenError = assertThrows(TokenExchangeError.class,
                    () -> callback(auth, Map.of("code", "secret-auth-code", "state", start.getState())));
            assertEquals(400, tokenError.getHttpStatus());
            assertEquals("invalid_grant", tokenError.getError());
            assertEquals("authorization code expired", tokenError.getErrorDescription());
            assertTrue(tokenError.getMessage().contains("400"));
            assertTrue(tokenError.getMessage().contains("invalid_grant"));
            assertFalse(tokenError.getMessage().contains(TestSupport.CLIENT_SECRET));
            assertFalse(tokenError.getMessage().contains("secret-auth-code"));

            // State was consumed even though exchange failed.
            assertThrows(InvalidRequest.class,
                    () -> callback(auth, Map.of("code", "c", "state", start.getState())));

            server.route("/connect/demo-app/token", request -> MockResponse.json(200, Map.of("access_token", "x")));
            LoginStartResult start2 = auth.startLogin();
            assertThrows(TokenExchangeError.class,
                    () -> callback(auth, Map.of("code", "c", "state", start2.getState())));

            server.route("/connect/demo-app/token", request -> MockResponse.text(200, "not json", "text/plain"));
            LoginStartResult start3 = auth.startLogin();
            assertThrows(TokenExchangeError.class,
                    () -> callback(auth, Map.of("code", "c", "state", start3.getState())));
        }
    }

    @Test
    void callbackRejectsInvalidIdTokenClaimsDeterministically() throws Exception {
        try (TestServer server = new TestServer()) {
            KeyPair goodKey = TestSupport.rsaKeyPair();
            KeyPair otherKey = TestSupport.rsaKeyPair();
            server.route("/connect/demo-app/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", goodKey.getPublic())));

            List<TokenCase> cases = List.of(
                    new TokenCase("nonce mismatch", overrides("nonce", "wrong"), null, goodKey, "k1"),
                    new TokenCase("missing nonce", overrides("nonce", null), null, goodKey, "k1"),
                    new TokenCase("aud mismatch", overrides("aud", "other"), null, goodKey, "k1"),
                    new TokenCase("aud array mismatch", overrides("aud", List.of("a", "b")), null, goodKey, "k1"),
                    new TokenCase("iss mismatch", overrides("iss", "https://evil.example/connect/demo-app"),
                            null, goodKey, "k1"),
                    new TokenCase("expired", overrides("exp", TestSupport.FIXED_NOW - 61L), null, goodKey, "k1"),
                    new TokenCase("missing exp", overrides("exp", null), null, goodKey, "k1"),
                    new TokenCase("future iat", overrides("iat", TestSupport.FIXED_NOW + 61L), null, goodKey, "k1"),
                    new TokenCase("missing sub", overrides("sub", null), null, goodKey, "k1"),
                    new TokenCase("empty sub", overrides("sub", ""), null, goodKey, "k1"),
                    new TokenCase("bad signature", overrides(), null, otherKey, "k1"),
                    new TokenCase("unknown kid", overrides(), null, goodKey, "other-kid"),
                    new TokenCase("alg HS256", overrides(), "HS256", goodKey, "k1"),
                    new TokenCase("alg RS512", overrides(), "RS512", goodKey, "k1"));
            for (TokenCase tokenCase : cases) {
                MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
                Config config = TestSupport.configBuilder(server).build();
                CapturingPendingStore pendingStore = new CapturingPendingStore(clock);
                Auth auth = Auth.builder(config)
                        .pendingLoginStore(pendingStore)
                        .clock(clock)
                        .build();
                server.route("/connect/demo-app/token", request -> {
                    PendingLogin pending = pendingStore.last;
                    Map<String, Object> claims = TestSupport.idTokenClaims(pending.getNonce(), clock.getSeconds());
                    claims.put("iss", config.getIssuer());
                    for (Map.Entry<String, Object> entry : tokenCase.overrides.entrySet()) {
                        if (entry.getValue() == null) {
                            claims.remove(entry.getKey());
                        } else {
                            claims.put(entry.getKey(), entry.getValue());
                        }
                    }
                    Map<String, Object> header = TestSupport.jwtHeader(tokenCase.kid, "JWT");
                    if (tokenCase.alg != null) {
                        header.put("alg", tokenCase.alg);
                    }
                    String token = TestSupport.signJwt(header, claims, tokenCase.key.getPrivate());
                    return MockResponse.json(200, Map.of("id_token", token));
                });
                LoginStartResult start = auth.startLogin();
                assertThrows(InvalidToken.class,
                        () -> callback(auth, Map.of("code", "c", "state", start.getState())),
                        tokenCase.name);
            }
        }
    }

    private static Map<String, Object> overrides(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    private static final class TokenCase {
        final String name;
        final Map<String, Object> overrides;
        final String alg;
        final KeyPair key;
        final String kid;

        TokenCase(String name, Map<String, Object> overrides, String alg, KeyPair key, String kid) {
            this.name = name;
            this.overrides = overrides;
            this.alg = alg;
            this.key = key;
            this.kid = kid;
        }
    }
}
