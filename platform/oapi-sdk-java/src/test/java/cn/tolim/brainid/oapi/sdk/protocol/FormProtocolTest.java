package cn.tolim.brainid.oapi.sdk.protocol;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cn.tolim.brainid.oapi.sdk.auth.Auth;
import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.crypto.UrlCodec;
import cn.tolim.brainid.oapi.sdk.error.InvalidRequest;
import cn.tolim.brainid.oapi.sdk.model.AuthResult;
import cn.tolim.brainid.oapi.sdk.model.HttpResponse;
import cn.tolim.brainid.oapi.sdk.model.LoginStartResult;
import cn.tolim.brainid.oapi.sdk.model.Request;
import cn.tolim.brainid.oapi.sdk.model.Session;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MockResponse;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MutableClock;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.TestServer;
import java.security.KeyPair;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FormProtocolTest {
    private static AuthResult callback(Auth auth, Map<String, String> params) {
        return auth.handleCallback(params, auth.startLogin().getState());
    }

    @Test
    void startLoginUsesUnifiedLoginEndpoint() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).protocol("form").build();
            Auth auth = TestSupport.auth(config, clock);
            LoginStartResult start = auth.startLogin("/ignored");
            assertEquals(server.baseUrl() + "/connect/demo-app/login", start.getUrl());
            assertNotNull(start.getState());
            assertFalse(start.getState().isEmpty());
            LoginStartResult second = auth.startLogin();
            assertFalse(start.getState().equals(second.getState()));
        }
    }

    @Test
    void defaultFieldsCreateSessionWithoutPassword() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).protocol("form").build();
            Auth auth = TestSupport.auth(config, clock);
            Map<String, String> params = new LinkedHashMap<>();
            params.put("username", "alice");
            params.put("password", "SuperSecret!123");
            params.put("email", "alice@example.com");
            params.put("department", "sales");
            params.put("remember", "true");
            AuthResult result = callback(auth, params);
            Session session = result.getSession();
            assertEquals("/", result.getRedirectAfter());
            assertEquals("alice", session.getSubject());
            assertNull(session.getSid());
            assertEquals("", session.getIdToken());
            assertEquals("", session.getAccessToken());
            Map<String, Object> claims = session.getClaims();
            assertEquals("alice", claims.get("sub"));
            assertEquals("alice", claims.get("username"));
            assertEquals("alice@example.com", claims.get("email"));
            assertEquals("sales", claims.get("department"));
            assertFalse(claims.containsKey("password"));
            for (Object value : claims.values()) {
                assertFalse(String.valueOf(value).contains("SuperSecret!123"));
            }
            assertTrue(!session.toString().contains("SuperSecret!123"));
            assertNotNull(auth.getSessionStore().findById(session.getSessionId()));

            HttpResponse check = auth.handleSessionCheck(
                    Map.of("Cookie", "brainid_session=" + session.getSessionId()));
            assertEquals(200, check.getStatus());
            Map<String, Object> checkBody = TestSupport.jsonObject(check.getBodyText());
            assertEquals(Boolean.TRUE, checkBody.get("authenticated"));
            assertEquals("alice", checkBody.get("subject"));
            assertNull(checkBody.get("sid"));

            HttpResponse localLogout = auth.handleLocalLogout(session.getSessionId());
            assertEquals(302, localLogout.getStatus());
            assertEquals(server.baseUrl() + "/connect/logout", localLogout.getHeader("Location"));
            assertTrue(localLogout.getHeader("Set-Cookie").startsWith("brainid_session=; Path=/; Max-Age=0"));
            assertEquals(401, auth.handleSessionCheck(
                    Map.of("Cookie", "brainid_session=" + session.getSessionId())).getStatus());
        }
    }

    @Test
    void customFieldsAndSubjectFieldAndRoutePostCallback() throws Exception {
        try (TestServer server = new TestServer()) {
            KeyPair keyPair = TestSupport.rsaKeyPair();
            server.route("/connect/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", keyPair.getPublic())));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server)
                    .protocol("form")
                    .formUsernameField("user")
                    .formPasswordField("passcode")
                    .formSubjectField("uid")
                    .build();
            Auth auth = TestSupport.auth(config, clock);
            String state = auth.startLogin().getState();
            HttpResponse post = auth.handleRoute(Request.builder()
                    .method("POST")
                    .path("/auth/callback")
                    .headers(Map.of("Cookie", "brainid_login_state=" + state))
                    .contentType("application/x-www-form-urlencoded")
                    .body("user=bob&passcode=TopSecretPass&uid=uid-42&login_type=sso")
                    .build());
            assertEquals(302, post.getStatus());
            assertEquals("/", post.getHeader("Location"));
            String setCookie = post.getHeader("Set-Cookie");
            assertTrue(setCookie.startsWith("brainid_session="));
            assertTrue(setCookie.contains("; Path=/; Max-Age=18000; HttpOnly; SameSite=Lax"));
            String sessionId = setCookie.split(";")[0].split("=")[1];
            Session session = auth.authenticateSession(sessionId);
            assertNotNull(session);
            assertEquals("uid-42", session.getSubject());
            assertEquals("bob", session.getClaims().get("username"));
            assertEquals("uid-42", session.getClaims().get("sub"));
            assertEquals("sso", session.getClaims().get("login_type"));
            assertFalse(session.getClaims().containsKey("passcode"));
            assertFalse(session.getClaims().containsValue("TopSecretPass"));
            assertEquals(401, auth.handleSessionCheck(
                    Map.of("Cookie", "brainid_session=missing")).getStatus());

            // Logout notification by sub removes the form session (sid absent).
            Map<String, Object> logoutClaims = new LinkedHashMap<>();
            logoutClaims.put("iss", config.getIssuer());
            logoutClaims.put("aud", List.of(TestSupport.CLIENT_ID));
            logoutClaims.put("iat", clock.getSeconds());
            logoutClaims.put("jti", "form-logout-jti");
            logoutClaims.put("sub", "uid-42");
            logoutClaims.put("events", TestSupport.backchannelEvents());
            String logoutToken = TestSupport.logoutToken(keyPair.getPrivate(), "k1", logoutClaims);
            assertEquals(200, auth.handleLogoutNotification(Request.builder()
                    .method("POST").contentType("application/jwt").body(logoutToken).build()).getStatus());
            assertEquals(401, auth.handleSessionCheck(
                    Map.of("Cookie", "brainid_session=" + sessionId)).getStatus());

            // Blank subject field value falls back to username.
            Session fallback = callback(auth, Map.of("user", "carol", "passcode", "pw",
                    "uid", "   ")).getSession();
            assertEquals("carol", fallback.getSubject());
        }
    }

    @Test
    void missingUsernameFailsWithoutLeakingPassword() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).protocol("form").build();
            Auth auth = TestSupport.auth(config, clock);
            InvalidRequest exception = assertThrows(InvalidRequest.class,
                    () -> callback(auth, Map.of("password", "DoNotLeakMe", "email", "x@example.com")));
            assertFalse(exception.getMessage().contains("DoNotLeakMe"));
            assertThrows(InvalidRequest.class, () -> callback(auth, Map.of("username", "  ")));
            assertThrows(InvalidRequest.class, () -> callback(auth, Map.of()));

            String state = auth.startLogin().getState();
            HttpResponse routeError = auth.handleRoute(Request.builder()
                    .method("POST")
                    .path("/auth/callback")
                    .headers(Map.of("Cookie", "brainid_login_state=" + state))
                    .contentType("application/x-www-form-urlencoded")
                    .body("password=HiddenPass&email=x%40example.com")
                    .build());
            assertEquals(400, routeError.getStatus());
            assertEquals("application/json", routeError.getHeader("Content-Type"));
            assertFalse(routeError.getBodyText().contains("HiddenPass"));
            assertEquals("invalid_request",
                    TestSupport.jsonObject(routeError.getBodyText()).get("error"));
        }
    }

    @Test
    void passwordFieldCannotBecomeUsernameFieldOrSessionSubject() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config collidingUsername = TestSupport.configBuilder(server)
                    .protocol("form")
                    .formUsernameField("password")
                    .formPasswordField("password")
                    .build();
            Auth collidingAuth = TestSupport.auth(collidingUsername, clock);
            InvalidRequest collisionError = assertThrows(InvalidRequest.class,
                    () -> callback(collidingAuth, Map.of("password", "DoNotLeakSecret")));
            assertFalse(collisionError.getMessage().contains("DoNotLeakSecret"));

            String state = collidingAuth.startLogin().getState();
            HttpResponse routeError = collidingAuth.handleRoute(Request.builder()
                    .method("POST")
                    .path("/auth/callback")
                    .headers(Map.of("Cookie", "brainid_login_state=" + state))
                    .contentType("application/x-www-form-urlencoded")
                    .body("password=DoNotLeakSecret")
                    .build());
            assertEquals(400, routeError.getStatus());
            assertFalse(routeError.getBodyText().contains("DoNotLeakSecret"));
            assertEquals("invalid_request",
                    TestSupport.jsonObject(routeError.getBodyText()).get("error"));

            Config collidingSubject = TestSupport.configBuilder(server)
                    .protocol("form")
                    .formUsernameField("username")
                    .formPasswordField("password")
                    .formSubjectField("password")
                    .build();
            Auth subjectAuth = TestSupport.auth(collidingSubject, clock);
            Session session = callback(subjectAuth,
                    Map.of("username", "alice", "password", "HiddenSecret")).getSession();
            assertEquals("alice", session.getSubject());
            assertEquals("alice", session.getClaims().get("sub"));
            assertEquals("alice", session.getClaims().get("username"));
            assertFalse(session.getClaims().containsKey("password"));
            for (Object value : session.getClaims().values()) {
                assertFalse(String.valueOf(value).contains("HiddenSecret"));
            }
            assertFalse(session.toString().contains("HiddenSecret"));
        }
    }

    @Test
    void formRequestDecodesUrlEncodedValues() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).protocol("form").build();
            Auth auth = TestSupport.auth(config, clock);
            String body = "username=" + UrlCodec.encode("alice smith")
                    + "&password=" + UrlCodec.encode("p@ss word");
            String state = auth.startLogin().getState();
            HttpResponse response = auth.handleRoute(Request.builder()
                    .method("POST")
                    .path("/auth/callback")
                    .headers(Map.of("Cookie", "brainid_login_state=" + state))
                    .contentType("application/x-www-form-urlencoded; charset=UTF-8")
                    .body(body)
                    .build());
            assertEquals(302, response.getStatus());
        }
    }
}
