package cn.tolim.brainid.oapi.sdk.auth;

import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MockResponse;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MutableClock;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.TestServer;
import java.net.URI;
import java.security.KeyPair;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.crypto.UrlCodec;
import cn.tolim.brainid.oapi.sdk.model.HttpResponse;
import cn.tolim.brainid.oapi.sdk.model.Request;
import cn.tolim.brainid.oapi.sdk.model.Session;

class LocalLogoutTest {
    static KeyPair key1;

    @BeforeAll
    static void generateKey() {
        key1 = TestSupport.rsaKeyPair();
    }

    private static void assertClearCookie(HttpResponse response, boolean secure) {
        String expected = "brainid_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax"
                + (secure ? "; Secure" : "");
        assertEquals(expected, response.getHeader("Set-Cookie"));
    }

    @Test
    void localLogoutRedirectsWithFullParametersAndRevokesSession() throws Exception {
        try (TestServer server = new TestServer()) {
            server.route("/connect/demo-app/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", key1.getPublic())));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            String idToken = "id.token+special/chars=1";
            Session session = new Session("sess-1", "user-1", "sid-1", idToken, "access-1", "refresh-1",
                    Map.of("sub", "user-1"), clock.getSeconds(), clock.getSeconds(),
                    clock.getSeconds() + 18000);
            auth.getSessionStore().save(session);
            HttpResponse response = auth.handleLocalLogout("sess-1");
            assertEquals(302, response.getStatus());
            assertEquals("no-store", response.getHeader("Cache-Control"));
            assertClearCookie(response, false);
            assertEquals(0, response.getBody().length);
            String location = response.getHeader("Location");
            assertNotNull(location);
            assertTrue(location.startsWith(server.baseUrl() + "/connect/logout?"));
            URI uri = URI.create(location);
            assertEquals("/connect/logout", uri.getPath());
            Map<String, String> query = UrlCodec.parseForm(uri.getRawQuery());
            assertEquals(idToken, query.get("id_token_hint"));
            assertEquals(TestSupport.CLIENT_ID, query.get("client_id"));
            assertEquals(TestSupport.POST_LOGOUT_REDIRECT_URI, query.get("post_logout_redirect_uri"));
            assertTrue(query.get("state").matches("[A-Za-z0-9_-]{32}"));
            assertNull(auth.getSessionStore().findById("sess-1"));
            assertNull(auth.authenticateSession("sess-1"));
            assertTrue(auth.getRevocationStore().revokedSid("sid-1"));
            assertTrue(auth.getRevocationStore().revokedSubject("user-1"));

            // Stateless bearer token carrying the revoked sid is rejected immediately.
            Map<String, Object> claims = new LinkedHashMap<>();
            claims.put("iss", config.getIssuer());
            claims.put("aud", TestSupport.CLIENT_ID);
            claims.put("sub", "user-1");
            claims.put("sid", "sid-1");
            claims.put("iat", clock.getSeconds());
            claims.put("exp", clock.getSeconds() + 3600);
            String bearer = TestSupport.signJwt(TestSupport.jwtHeader("k1", "JWT"), claims, key1.getPrivate());
            assertNull(auth.verifyBearerToken(bearer));
        }
    }

    @Test
    void localLogoutAddsSecureAttributeWhenConfigured() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).cookieSecure(true).build();
            Auth auth = TestSupport.auth(config, clock);
            auth.getSessionStore().save(TestSupport.newSession("sess-secure", "user-2", null, null,
                    clock.getSeconds()));
            HttpResponse response = auth.handleLocalLogout("sess-secure");
            assertEquals(302, response.getStatus());
            assertClearCookie(response, true);
            assertFalse(auth.getRevocationStore().revokedSid("sid-1"));
            assertTrue(auth.getRevocationStore().revokedSubject("user-2"));
        }
    }

    @Test
    void localLogoutWithoutSessionStillRedirectsAndClearsCookie() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            HttpResponse unknown = auth.handleLocalLogout("unknown-session");
            assertEquals(302, unknown.getStatus());
            assertEquals(server.baseUrl() + "/connect/logout", unknown.getHeader("Location"));
            assertClearCookie(unknown, false);
            assertEquals("no-store", unknown.getHeader("Cache-Control"));

            HttpResponse nullSession = auth.handleLocalLogout((String) null);
            assertEquals(302, nullSession.getStatus());
            assertEquals(server.baseUrl() + "/connect/logout", nullSession.getHeader("Location"));
            assertClearCookie(nullSession, false);
        }
    }

    @Test
    void logoutRedirectUrlBuildsEncodedUrlAndState() {
        Config config = TestSupport.configBuilder("https://auth.example.com").build();
        Auth auth = new Auth(config);
        assertEquals("https://auth.example.com/connect/logout", auth.logoutRedirectUrl(null));
        assertEquals("https://auth.example.com/connect/logout", auth.logoutRedirectUrl(""));
        String idToken = "a.b+c/d=e&f";
        String url = auth.logoutRedirectUrl(idToken);
        assertTrue(url.startsWith("https://auth.example.com/connect/logout?"));
        URI uri = URI.create(url);
        Map<String, String> query = UrlCodec.parseForm(uri.getRawQuery());
        assertEquals(idToken, query.get("id_token_hint"));
        assertEquals(TestSupport.CLIENT_ID, query.get("client_id"));
        assertEquals(TestSupport.POST_LOGOUT_REDIRECT_URI, query.get("post_logout_redirect_uri"));
        String state = query.get("state");
        assertTrue(state.matches("[A-Za-z0-9_-]{32}"));
        String state2 = UrlCodec.parseForm(URI.create(auth.logoutRedirectUrl(idToken)).getRawQuery())
                .get("state");
        assertNotEquals(state, state2);
    }

    @Test
    void localLogoutRequestAndRouteHandling() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            auth.getSessionStore().save(TestSupport.newSession("sess-route", "user-r", "sid-r",
                    "id-route-token", clock.getSeconds()));

            HttpResponse viaCookie = auth.handleLocalLogout(Request.builder()
                    .method("GET")
                    .path("/logout")
                    .header("Cookie", "theme=dark; brainid_session=sess-route")
                    .build());
            assertEquals(302, viaCookie.getStatus());
            assertTrue(viaCookie.getHeader("Location").contains("id_token_hint=id-route-token"));
            assertNull(auth.getSessionStore().findById("sess-route"));

            HttpResponse routeGet = auth.handleRoute(Request.builder()
                    .method("GET").path("/logout").build());
            assertEquals(302, routeGet.getStatus());
            assertEquals(server.baseUrl() + "/connect/logout", routeGet.getHeader("Location"));
            assertClearCookie(routeGet, false);

            HttpResponse routePost = auth.handleRoute(Request.builder()
                    .method("POST").path("/logout").build());
            assertEquals(302, routePost.getStatus());
            assertClearCookie(routePost, false);

            HttpResponse routeWrongMethod = auth.handleRoute(Request.builder()
                    .method("PUT").path("/logout").build());
            assertEquals(405, routeWrongMethod.getStatus());
            assertEquals("GET, POST", routeWrongMethod.getHeader("Allow"));
            assertEquals("no-store", routeWrongMethod.getHeader("Cache-Control"));
            assertEquals("method_not_allowed",
                    TestSupport.jsonObject(routeWrongMethod.getBodyText()).get("error"));
        }
    }

    @Test
    void afterLogoutNotificationAndLocalLogoutSessionCheckIs401() throws Exception {
        try (TestServer server = new TestServer()) {
            server.route("/connect/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", key1.getPublic())));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            auth.getSessionStore().save(TestSupport.newSession("sess-notify", "user-1", "sid-1",
                    "id-1", clock.getSeconds()));
            auth.getSessionStore().save(TestSupport.newSession("sess-local", "user-2", "sid-2",
                    "id-2", clock.getSeconds()));
            Map<String, Object> claims = new LinkedHashMap<>();
            claims.put("iss", config.getIssuer());
            claims.put("aud", List.of(TestSupport.CLIENT_ID));
            claims.put("iat", clock.getSeconds());
            claims.put("jti", "jti-sess-check");
            claims.put("sid", "sid-1");
            claims.put("sub", "user-1");
            claims.put("events", TestSupport.backchannelEvents());
            String token = TestSupport.logoutToken(key1.getPrivate(), "k1", claims);
            HttpResponse notification = auth.handleLogoutNotification(Request.builder()
                    .method("POST")
                    .contentType("application/jwt")
                    .body(token)
                    .build());
            assertEquals(200, notification.getStatus());
            HttpResponse afterNotification = auth.handleSessionCheck(
                    Map.of("Cookie", "brainid_session=sess-notify"));
            assertEquals(401, afterNotification.getStatus());
            assertEquals(Map.of("authenticated", false),
                    TestSupport.jsonObject(afterNotification.getBodyText()));

            assertEquals(200, auth.handleSessionCheck(
                    Map.of("Cookie", "brainid_session=sess-local")).getStatus());
            assertEquals(302, auth.handleLocalLogout("sess-local").getStatus());
            assertEquals(401, auth.handleSessionCheck(
                    Map.of("Cookie", "brainid_session=sess-local")).getStatus());
        }
    }
}
