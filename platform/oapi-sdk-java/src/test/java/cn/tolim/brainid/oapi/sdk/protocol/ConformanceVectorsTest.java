package cn.tolim.brainid.oapi.sdk.protocol;

import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MockResponse;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MutableClock;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.TestServer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import cn.tolim.brainid.oapi.sdk.auth.Auth;
import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.crypto.Json;
import cn.tolim.brainid.oapi.sdk.error.InvalidToken;
import cn.tolim.brainid.oapi.sdk.model.HttpResponse;
import cn.tolim.brainid.oapi.sdk.model.Request;

class ConformanceVectorsTest {
    @Test
    void sharedContractVectorsAreAccepted() throws Exception {
        Path vectorsPath = Path.of("..", "contract-fixtures", "vectors.json");
        Assumptions.assumeTrue(Files.exists(vectorsPath),
                "shared contract-fixtures/vectors.json is not available");
        Map<String, Object> vectors = Json.asObject(Json.parse(
                Files.readString(vectorsPath, StandardCharsets.UTF_8)));
        assertNotNull(vectors);
        long now = Json.asLong(vectors.get("now"));
        Map<String, Object> cfg = Json.asObject(vectors.get("config"));
        Map<String, Object> jwksDoc = Json.asObject(vectors.get("jwks"));
        Map<String, Object> tokens = Json.asObject(vectors.get("tokens"));
        Map<String, Object> expected = Json.asObject(vectors.get("expected"));
        try (TestServer server = new TestServer()) {
            server.route("/connect/jwks", req -> MockResponse.json(200, jwksDoc));
            server.route("/connect/demo-app/jwks", req -> MockResponse.json(200, jwksDoc));
            MutableClock clock = new MutableClock(now);
            Config config = Config.builder()
                    .authBaseUrl(Json.asString(cfg.get("auth_base_url")))
                    .authInternalBaseUrl(server.baseUrl())
                    .appCode(Json.asString(cfg.get("app_code")))
                    .clientId(Json.asString(cfg.get("client_id")))
                    .clientSecret(Json.asString(cfg.get("client_secret")))
                    .redirectUri(Json.asString(cfg.get("redirect_uri")))
                    .postLogoutRedirectUri(Json.asString(cfg.get("post_logout_redirect_uri")))
                    .logoutJwksUri(server.url("/connect/jwks"))
                    .build();
            Auth auth = new Auth(config, clock);
            auth.getSessionStore().save(TestSupport.newSession("sess-1", "user-1", "sid-hash-1",
                    "id-token", now));

            String validLogout = Json.asString(tokens.get("logout_valid"));
            HttpResponse response = auth.handleLogoutNotification(Request.builder()
                    .method("POST")
                    .contentType("application/jwt")
                    .body(validLogout)
                    .build());
            assertEquals(200, response.getStatus());
            Map<String, Object> body = Json.asObject(Json.parse(response.getBodyText()));
            assertEquals(Boolean.TRUE, body.get("ok"));
            assertNull(auth.getSessionStore().findById("sess-1"));

            String challengeToken = Json.asString(tokens.get("logout_test_challenge"));
            HttpResponse challengeResponse = auth.handleLogoutNotification(Request.builder()
                    .method("POST")
                    .contentType("application/jwt")
                    .body(challengeToken)
                    .build());
            assertEquals(200, challengeResponse.getStatus());
            Map<String, Object> challengeBody = Json.asObject(Json.parse(challengeResponse.getBodyText()));
            assertEquals(Boolean.TRUE, challengeBody.get("test"));
            assertEquals(Json.asString(expected.get("challenge_proof_hex")), challengeBody.get("proof"));

            String idToken = Json.asString(tokens.get("id_token_valid"));
            Map<String, Object> claims = auth.verifyIdToken(idToken, "nonce-1");
            assertEquals("user-1", claims.get("sub"));
            assertEquals("sid-hash-1", claims.get("sid"));
            assertEquals("alice", claims.get("preferred_username"));
            assertThrows(InvalidToken.class, () -> auth.verifyIdToken(idToken, "nonce-2"));
        }
    }
}
