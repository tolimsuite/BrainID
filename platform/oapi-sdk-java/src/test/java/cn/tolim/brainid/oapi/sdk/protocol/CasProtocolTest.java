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
import cn.tolim.brainid.oapi.sdk.error.InvalidToken;
import cn.tolim.brainid.oapi.sdk.error.ServerError;
import cn.tolim.brainid.oapi.sdk.model.AuthResult;
import cn.tolim.brainid.oapi.sdk.model.HttpResponse;
import cn.tolim.brainid.oapi.sdk.model.LoginStartResult;
import cn.tolim.brainid.oapi.sdk.model.Session;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MockResponse;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MutableClock;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.RecordedRequest;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.TestServer;
import java.net.URI;
import java.security.KeyPair;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CasProtocolTest {
    private static AuthResult callback(Auth auth, Map<String, String> params) {
        return auth.handleCallback(params, auth.startLogin().getState());
    }

    private static final String SUCCESS_XML = """
            <?xml version="1.0" encoding="UTF-8"?>
            <cas:serviceResponse xmlns:cas="http://www.yale.edu/tp/cas">
              <cas:authenticationSuccess>
                <cas:user>cas-alice</cas:user>
                <cas:attributes>
                  <cas:userId>user-123</cas:userId>
                  <cas:username>alice</cas:username>
                  <cas:email>alice@example.com</cas:email>
                  <cas:phone>13800000000</cas:phone>
                  <cas:displayName>Alice Example</cas:displayName>
                  <cas:nickName>ali</cas:nickName>
                  <cas:department>engineering</cas:department>
                </cas:attributes>
              </cas:authenticationSuccess>
            </cas:serviceResponse>
            """;

    @Test
    void startLoginUsesUnifiedLoginWithService() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).protocol("caS").build();
            Auth auth = TestSupport.auth(config, clock);
            LoginStartResult start = auth.startLogin("/dashboard");
            URI uri = URI.create(start.getUrl());
            assertEquals(server.baseUrl() + "/connect/demo-app/login", uri.toString().split("\\?")[0]);
            Map<String, String> query = UrlCodec.parseForm(uri.getRawQuery());
            assertEquals(TestSupport.REDIRECT_URI, query.get("service"));
            assertNotNull(start.getState());
            assertFalse(start.getState().isEmpty());
            LoginStartResult second = auth.startLogin("/other");
            assertFalse(start.getState().equals(second.getState()));

            Config custom = TestSupport.configBuilder(server)
                    .protocol("cas")
                    .casServiceUrl("https://app.example.com/custom-cas")
                    .build();
            String customUrl = new Auth(custom, clock).startLogin("/ignored").getUrl();
            assertEquals("https://app.example.com/custom-cas",
                    UrlCodec.parseForm(URI.create(customUrl).getRawQuery()).get("service"));
        }
    }

    @Test
    void callbackValidatesTicketAndBuildsSessionFromAttributes() throws Exception {
        try (TestServer server = new TestServer()) {
            KeyPair keyPair = TestSupport.rsaKeyPair();
            server.route("/connect/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", keyPair.getPublic())));
            server.route("/connect/demo-app/cas/p3/serviceValidate",
                    req -> MockResponse.text(200, SUCCESS_XML, "application/xml"));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).protocol("cas").build();
            Auth auth = TestSupport.auth(config, clock);
            AuthResult result = callback(auth, Map.of("ticket", "ST-12345"));
            Session session = result.getSession();
            assertEquals("/", result.getRedirectAfter());
            assertEquals("user-123", session.getSubject());
            assertNull(session.getSid());
            assertEquals("", session.getIdToken());
            assertEquals("", session.getAccessToken());
            Map<String, Object> claims = session.getClaims();
            assertEquals("user-123", claims.get("sub"));
            assertEquals("alice", claims.get("username"));
            assertEquals("alice", claims.get("preferred_username"));
            assertEquals("Alice Example", claims.get("name"));
            assertEquals("alice@example.com", claims.get("email"));
            assertEquals("13800000000", claims.get("phone"));
            assertEquals("cas-alice", claims.get("cas_user"));
            assertEquals("ali", claims.get("nickName"));
            assertEquals("engineering", claims.get("department"));
            assertEquals("user-123", claims.get("userId"));
            assertEquals(clock.getSeconds(), session.getCreatedAt());
            assertEquals(clock.getSeconds() + 18000, session.getExpiresAt());
            assertNotNull(auth.getSessionStore().findById(session.getSessionId()));

            List<RecordedRequest> requests = server.requestsTo("/connect/demo-app/cas/p3/serviceValidate");
            assertEquals(1, requests.size());
            RecordedRequest request = requests.get(0);
            assertEquals("GET", request.method);
            assertEquals("application/xml", request.header("Accept"));
            Map<String, String> query = UrlCodec.parseForm(request.rawQuery);
            assertEquals(TestSupport.REDIRECT_URI, query.get("service"));
            assertEquals("ST-12345", query.get("ticket"));

            HttpResponse sessionCheck = auth.handleSessionCheck(
                    Map.of("Cookie", "brainid_session=" + session.getSessionId()));
            assertEquals(200, sessionCheck.getStatus());
            assertEquals(Boolean.TRUE, TestSupport.jsonObject(sessionCheck.getBodyText()).get("authenticated"));

            // Unified logout notification by sub deletes the CAS session (no sid).
            Map<String, Object> logoutClaims = new LinkedHashMap<>();
            logoutClaims.put("iss", config.getIssuer());
            logoutClaims.put("aud", List.of(TestSupport.CLIENT_ID));
            logoutClaims.put("iat", clock.getSeconds());
            logoutClaims.put("jti", "cas-logout-jti");
            logoutClaims.put("sub", "user-123");
            logoutClaims.put("events", TestSupport.backchannelEvents());
            String logoutToken = TestSupport.logoutToken(keyPair.getPrivate(), "k1", logoutClaims);
            HttpResponse notification = auth.handleLogoutNotification(
                    cn.tolim.brainid.oapi.sdk.model.Request.builder()
                            .method("POST")
                            .contentType("application/jwt")
                            .body(logoutToken)
                            .build());
            assertEquals(200, notification.getStatus());
            assertEquals(401, auth.handleSessionCheck(
                    Map.of("Cookie", "brainid_session=" + session.getSessionId())).getStatus());
        }
    }

    @Test
    void casFallbackSubjectAndUsernameUseCasUser() throws Exception {
        try (TestServer server = new TestServer()) {
            String minimal = "<cas:serviceResponse xmlns:cas=\"http://www.yale.edu/tp/cas\">"
                    + "<cas:authenticationSuccess><cas:user>plain-user</cas:user>"
                    + "</cas:authenticationSuccess></cas:serviceResponse>";
            server.route("/connect/demo-app/cas/p3/serviceValidate",
                    req -> MockResponse.text(200, minimal, "application/xml"));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).protocol("cas").build();
            Auth auth = TestSupport.auth(config, clock);
            Session session = callback(auth, Map.of("ticket", "ST-1")).getSession();
            assertEquals("plain-user", session.getSubject());
            assertEquals("plain-user", session.getClaims().get("sub"));
            assertEquals("plain-user", session.getClaims().get("username"));
            assertEquals("plain-user", session.getClaims().get("preferred_username"));
            assertEquals("plain-user", session.getClaims().get("cas_user"));
            assertNull(session.getSid());
        }
    }

    @Test
    void emptyOrMissingCasUserFallsBackToUserIdAttribute() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).protocol("cas").build();
            Auth auth = TestSupport.auth(config, clock);

            String prefix = "<cas:serviceResponse xmlns:cas=\"http://www.yale.edu/tp/cas\">"
                    + "<cas:authenticationSuccess>";
            String suffix = "</cas:authenticationSuccess></cas:serviceResponse>";
            server.route("/connect/demo-app/cas/p3/serviceValidate", req -> MockResponse.text(200,
                    prefix + "<cas:user></cas:user><cas:attributes><cas:userId>user-42</cas:userId>"
                            + "</cas:attributes>" + suffix, "application/xml"));
            Session emptyUser = callback(auth, Map.of("ticket", "ST-empty-user")).getSession();
            assertEquals("user-42", emptyUser.getSubject());
            assertEquals("user-42", emptyUser.getClaims().get("sub"));
            assertEquals("", emptyUser.getClaims().get("cas_user"));

            server.route("/connect/demo-app/cas/p3/serviceValidate", req -> MockResponse.text(200,
                    prefix + "<cas:attributes><cas:userId>user-43</cas:userId></cas:attributes>"
                            + suffix, "application/xml"));
            Session missingUser = callback(auth, Map.of("ticket", "ST-missing-user")).getSession();
            assertEquals("user-43", missingUser.getSubject());
            assertEquals("", missingUser.getClaims().get("cas_user"));

            server.route("/connect/demo-app/cas/p3/serviceValidate", req -> MockResponse.text(200,
                    prefix + "<cas:user>  </cas:user><cas:attributes>"
                            + "<cas:userId>   </cas:userId></cas:attributes>" + suffix,
                    "application/xml"));
            assertThrows(InvalidToken.class,
                    () -> callback(auth, Map.of("ticket", "ST-both-empty")));

            server.route("/connect/demo-app/cas/p3/serviceValidate", req -> MockResponse.text(200,
                    prefix + "<cas:user></cas:user>" + suffix, "application/xml"));
            assertThrows(InvalidToken.class,
                    () -> callback(auth, Map.of("ticket", "ST-no-userid")));

            server.route("/connect/demo-app/cas/p3/serviceValidate", req -> MockResponse.text(200,
                    prefix + "<cas:user>cas-only</cas:user>" + suffix, "application/xml"));
            Session fallback = callback(auth, Map.of("ticket", "ST-cas-only")).getSession();
            assertEquals("cas-only", fallback.getSubject());
            assertEquals("cas-only", fallback.getClaims().get("username"));
        }
    }

    @Test
    void casErrorsAreClassified() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).protocol("cas").build();
            Auth auth = TestSupport.auth(config, clock);
            assertThrows(InvalidRequest.class, () -> callback(auth, Map.of()));
            assertThrows(InvalidRequest.class, () -> callback(auth, Map.of("ticket", "  ")));

            server.route("/connect/demo-app/cas/p3/serviceValidate", req -> MockResponse.text(200,
                    "<cas:serviceResponse xmlns:cas=\"http://www.yale.edu/tp/cas\">"
                            + "<cas:authenticationFailure code=\"INVALID_TICKET\">bad ticket"
                            + "</cas:authenticationFailure></cas:serviceResponse>",
                    "application/xml"));
            assertThrows(InvalidToken.class, () -> callback(auth, Map.of("ticket", "ST-bad")));

            server.route("/connect/demo-app/cas/p3/serviceValidate",
                    req -> MockResponse.text(200, "<broken", "application/xml"));
            assertThrows(InvalidToken.class, () -> callback(auth, Map.of("ticket", "ST-bad")));

            server.route("/connect/demo-app/cas/p3/serviceValidate",
                    req -> MockResponse.text(200, "<!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]>"
                            + "<cas:serviceResponse xmlns:cas=\"http://www.yale.edu/tp/cas\">"
                            + "<cas:authenticationSuccess><cas:user>&e;</cas:user>"
                            + "</cas:authenticationSuccess></cas:serviceResponse>", "application/xml"));
            assertThrows(InvalidToken.class, () -> callback(auth, Map.of("ticket", "ST-xxe")));

            server.route("/connect/demo-app/cas/p3/serviceValidate",
                    req -> MockResponse.text(200,
                            "<cas:serviceResponse xmlns:cas=\"http://www.yale.edu/tp/cas\">"
                                    + "<cas:authenticationSuccess></cas:authenticationSuccess>"
                                    + "</cas:serviceResponse>", "application/xml"));
            assertThrows(InvalidToken.class, () -> callback(auth, Map.of("ticket", "ST-empty")));

            server.route("/connect/demo-app/cas/p3/serviceValidate",
                    req -> MockResponse.text(200, "not xml", "text/plain"));
            assertThrows(InvalidToken.class, () -> callback(auth, Map.of("ticket", "ST-text")));

            server.route("/connect/demo-app/cas/p3/serviceValidate",
                    req -> MockResponse.text(500, "server error", "text/plain"));
            assertThrows(ServerError.class, () -> callback(auth, Map.of("ticket", "ST-500")));

            Config unreachable = TestSupport.configBuilder("http://127.0.0.1:1").protocol("cas").build();
            Auth unreachableAuth = TestSupport.auth(unreachable, clock);
            assertThrows(ServerError.class, () -> callback(unreachableAuth, Map.of("ticket", "ST-net")));
        }
    }

}
