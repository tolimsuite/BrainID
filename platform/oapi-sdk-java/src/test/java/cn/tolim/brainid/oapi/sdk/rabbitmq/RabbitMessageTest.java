package cn.tolim.brainid.oapi.sdk.rabbitmq;

import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MockResponse;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MutableClock;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.TestServer;
import java.security.KeyPair;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import cn.tolim.brainid.oapi.sdk.auth.Auth;
import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.crypto.Json;
import cn.tolim.brainid.oapi.sdk.model.LogoutOutcome;

class RabbitMessageTest {
    static KeyPair key1;
    static KeyPair key2;

    @BeforeAll
    static void generateKeys() {
        key1 = TestSupport.rsaKeyPair();
        key2 = TestSupport.rsaKeyPair();
    }

    private static Map<String, Object> claims(Config config, long now, String jti, String sid, String sub) {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", config.getIssuer());
        claims.put("aud", List.of(TestSupport.CLIENT_ID));
        claims.put("iat", now);
        claims.put("jti", jti);
        claims.put("sub", sub);
        claims.put("sid", sid);
        claims.put("events", TestSupport.backchannelEvents());
        return claims;
    }

    private static String message(String appId, String clientId, String token, String jwksUri) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (appId != null) {
            map.put("appId", appId);
        }
        if (clientId != null) {
            map.put("clientId", clientId);
        }
        if (token != null) {
            map.put("token", token);
        }
        if (jwksUri != null) {
            map.put("jwksUri", jwksUri);
        }
        return Json.stringify(map);
    }

    @Test
    void validMessageIsHandledWithCamelCaseFieldsAndFilters() throws Exception {
        try (TestServer server = new TestServer()) {
            server.route("/connect/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", key1.getPublic())));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).appId("app-1").build();
            Auth auth = TestSupport.auth(config, clock);
            auth.getSessionStore().save(TestSupport.newSession("sess-1", "user-1", "sid-1", "id-1",
                    clock.getSeconds()));
            String token = TestSupport.logoutToken(key1.getPrivate(), "k1",
                    claims(config, clock.getSeconds(), "msg-jti-1", "sid-1", "user-1"));
            String payload = message("app-1", TestSupport.CLIENT_ID, token, server.url("/connect/jwks"));
            LogoutOutcome outcome = auth.handleLogoutMessage(payload);
            assertEquals(LogoutOutcome.Status.OK, outcome.getStatus());
            assertTrue(outcome.isHandled());
            assertEquals(1, outcome.getDeletedSessions());
            assertFalse(outcome.isDuplicate());
            assertFalse(outcome.isTest());
            assertNull(outcome.getIgnoredReason());
            assertTrue(outcome.shouldAck());
            assertNull(auth.getSessionStore().findById("sess-1"));

            LogoutOutcome duplicate = auth.handleLogoutMessage(payload);
            assertEquals(LogoutOutcome.Status.DUPLICATE, duplicate.getStatus());
            assertTrue(duplicate.isHandled());
            assertTrue(duplicate.isDuplicate());
            assertTrue(duplicate.shouldAck());

            // Test challenge message.
            Map<String, Object> testClaims = claims(config, clock.getSeconds(), "msg-challenge", "sid-t", "user-t");
            testClaims.put("brainid_test", true);
            String challengeToken = TestSupport.logoutToken(key1.getPrivate(), "k1", testClaims);
            LogoutOutcome challenge = auth.handleLogoutMessage(
                    message("app-1", TestSupport.CLIENT_ID, challengeToken, null));
            assertEquals(LogoutOutcome.Status.TEST_CHALLENGE, challenge.getStatus());
            assertTrue(challenge.isHandled());
            assertTrue(challenge.isTest());
            assertEquals(Auth.computeTestProof("msg-challenge", TestSupport.CLIENT_SECRET),
                    challenge.getProof());
            assertTrue(challenge.shouldAck());
        }
    }

    @Test
    void clientIdAndAppIdFiltering() throws Exception {
        try (TestServer server = new TestServer()) {
            server.route("/connect/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", key1.getPublic())));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).appId("app-1").build();
            Auth auth = TestSupport.auth(config, clock);
            auth.getSessionStore().save(TestSupport.newSession("sess-1", "user-1", "sid-1", "id-1",
                    clock.getSeconds()));
            String token = TestSupport.logoutToken(key1.getPrivate(), "k1",
                    claims(config, clock.getSeconds(), "msg-filter", "sid-1", "user-1"));

            LogoutOutcome missingClient = auth.handleLogoutMessage(message("app-1", null, token, null));
            assertEquals(LogoutOutcome.Status.IGNORED, missingClient.getStatus());
            assertFalse(missingClient.isHandled());
            assertEquals("client_id_mismatch", missingClient.getIgnoredReason());
            assertTrue(missingClient.shouldAck());
            assertNotNull(auth.getSessionStore().findById("sess-1"));

            LogoutOutcome wrongClient = auth.handleLogoutMessage(
                    message("app-1", "other-client", token, null));
            assertEquals("client_id_mismatch", wrongClient.getIgnoredReason());
            assertNotNull(auth.getSessionStore().findById("sess-1"));

            LogoutOutcome wrongApp = auth.handleLogoutMessage(
                    message("app-2", TestSupport.CLIENT_ID, token, null));
            assertEquals(LogoutOutcome.Status.IGNORED, wrongApp.getStatus());
            assertEquals("app_id_mismatch", wrongApp.getIgnoredReason());
            assertFalse(wrongApp.isHandled());
            assertTrue(wrongApp.shouldAck());
            assertNotNull(auth.getSessionStore().findById("sess-1"));

            // Missing appId in message is not filtered even when config app_id is set.
            LogoutOutcome missingApp = auth.handleLogoutMessage(
                    message(null, TestSupport.CLIENT_ID, token, null));
            assertEquals(LogoutOutcome.Status.OK, missingApp.getStatus());
            assertEquals(1, missingApp.getDeletedSessions());
            assertNull(auth.getSessionStore().findById("sess-1"));

            // When config app_id is empty, any message appId is accepted.
            Auth noAppFilter = TestSupport.auth(TestSupport.configBuilder(server).build(), clock);
            noAppFilter.getSessionStore().save(TestSupport.newSession("sess-2", "user-2", "sid-2", "id-2",
                    clock.getSeconds()));
            String token2 = TestSupport.logoutToken(key1.getPrivate(), "k1",
                    claims(config, clock.getSeconds(), "msg-no-app-filter", "sid-2", "user-2"));
            LogoutOutcome accepted = noAppFilter.handleLogoutMessage(
                    message("some-other-app", TestSupport.CLIENT_ID, token2, null));
            assertEquals(LogoutOutcome.Status.OK, accepted.getStatus());
            assertEquals(1, accepted.getDeletedSessions());
        }
    }

    @Test
    void invalidMessagesAndInvalidTokensAreAckedPermanently() throws Exception {
        try (TestServer server = new TestServer()) {
            server.route("/connect/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", key1.getPublic())));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            auth.getSessionStore().save(TestSupport.newSession("sess-1", "user-1", "sid-1", "id-1",
                    clock.getSeconds()));

            List<String> invalidMessages = List.of(
                    "",
                    "{not-json",
                    "[]",
                    "null",
                    "{}",
                    "{\"clientId\":\"demo-client\"}",
                    "{\"clientId\":\"demo-client\",\"token\":\"\"}",
                    "{\"clientId\":\"demo-client\",\"token\":123}",
                    "{\"clientId\":\"demo-client\",\"token\":\"abc.def.ghi\",\"jwksUri\":123}");
            for (String payload : invalidMessages) {
                LogoutOutcome outcome = auth.handleLogoutMessage(payload);
                assertEquals(LogoutOutcome.Status.INVALID_MESSAGE, outcome.getStatus(), payload);
                assertFalse(outcome.isHandled());
                assertTrue(outcome.shouldAck(), payload);
                assertNotNull(outcome.getError());
            }
            // Missing token is invalid message even if clientId mismatches.
            assertEquals(LogoutOutcome.Status.INVALID_MESSAGE,
                    auth.handleLogoutMessage("{\"clientId\":\"other\"}").getStatus());

            Map<String, Object> tokenClaims = claims(config, clock.getSeconds(), "msg-bad-token", "sid-1", "user-1");
            String badSignature = TestSupport.logoutToken(key2.getPrivate(), "k1", tokenClaims);
            LogoutOutcome invalidToken = auth.handleLogoutMessage(
                    message(null, TestSupport.CLIENT_ID, badSignature, null));
            assertEquals(LogoutOutcome.Status.INVALID_TOKEN, invalidToken.getStatus());
            assertFalse(invalidToken.isHandled());
            assertTrue(invalidToken.shouldAck());
            assertNotNull(invalidToken.getError());
            assertNotNull(auth.getSessionStore().findById("sess-1"));
        }
    }

    @Test
    void serverErrorsAreNotAckedSoBrokerRequeues() throws Exception {
        try (TestServer server = new TestServer()) {
            server.route("/connect/jwks",
                    req -> MockResponse.text(500, "down", "text/plain"));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            String token = TestSupport.logoutToken(key1.getPrivate(), "k1",
                    claims(config, clock.getSeconds(), "msg-server-error", "sid-1", "user-1"));
            LogoutOutcome outcome = auth.handleLogoutMessage(
                    message(null, TestSupport.CLIENT_ID, token, null));
            assertEquals(LogoutOutcome.Status.SERVER_ERROR, outcome.getStatus());
            assertFalse(outcome.isHandled());
            assertFalse(outcome.shouldAck());
            assertNotNull(outcome.getError());
        }
    }

    @Test
    void jwksUriOverridePriorityInMessages() throws Exception {
        try (TestServer server = new TestServer()) {
            server.route("/connect/jwks", req -> MockResponse.text(500, "down", "text/plain"));
            server.route("/msg-jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", key1.getPublic())));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);

            Config config = TestSupport.configBuilder(server).build();
            Auth auth = TestSupport.auth(config, clock);
            String token = TestSupport.logoutToken(key1.getPrivate(), "k1",
                    claims(config, clock.getSeconds(), "msg-jwks-override", "sid-1", "user-1"));
            LogoutOutcome ok = auth.handleLogoutMessage(
                    message(null, TestSupport.CLIENT_ID, token, server.url("/msg-jwks")));
            assertEquals(LogoutOutcome.Status.OK, ok.getStatus());

            // Explicit config logout_jwks_uri wins over message jwksUri.
            Config explicitConfig = TestSupport.configBuilder(server)
                    .logoutJwksUri(server.url("/msg-jwks")).build();
            Auth explicitAuth = TestSupport.auth(explicitConfig, clock);
            String token2 = TestSupport.logoutToken(key1.getPrivate(), "k1",
                    claims(explicitConfig, clock.getSeconds(), "msg-explicit-wins", "sid-2", "user-2"));
            LogoutOutcome explicitOk = explicitAuth.handleLogoutMessage(
                    message(null, TestSupport.CLIENT_ID, token2, server.url("/connect/jwks")));
            assertEquals(LogoutOutcome.Status.OK, explicitOk.getStatus());

            // Explicit bad config URI is not overridden by a good message jwksUri.
            Config badExplicitConfig = TestSupport.configBuilder(server)
                    .logoutJwksUri(server.url("/connect/jwks")).build();
            Auth badExplicitAuth = TestSupport.auth(badExplicitConfig, clock);
            String token3 = TestSupport.logoutToken(key1.getPrivate(), "k1",
                    claims(badExplicitConfig, clock.getSeconds(), "msg-explicit-bad", "sid-3", "user-3"));
            LogoutOutcome serverError = badExplicitAuth.handleLogoutMessage(
                    message(null, TestSupport.CLIENT_ID, token3, server.url("/msg-jwks")));
            assertEquals(LogoutOutcome.Status.SERVER_ERROR, serverError.getStatus());
            assertFalse(serverError.shouldAck());
        }
    }

    @Test
    void rabbitConsumerIsDisabledWhenUrlMissing() throws Exception {
        try (TestServer server = new TestServer()) {
            Config config = TestSupport.configBuilder(server).build();
            Auth auth = new Auth(config);
            RabbitMQLogoutConsumer consumer = new RabbitMQLogoutConsumer(auth);
            assertFalse(consumer.isEnabled());
            consumer.start();
            consumer.close();
        }
    }
}
