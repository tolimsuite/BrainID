package cn.tolim.brainid.oapi.sdk.crypto;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import cn.tolim.brainid.oapi.sdk.crypto.HttpSupport;
import cn.tolim.brainid.oapi.sdk.crypto.JwksClient;
import cn.tolim.brainid.oapi.sdk.crypto.JwtCodec;
import cn.tolim.brainid.oapi.sdk.error.InvalidToken;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MockResponse;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.TestServer;
import java.security.KeyPair;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class JwksClientTest {

    @Test
    void refreshesJwksWhenCachedKidKeyCannotVerifySignature() throws Exception {
        try (TestServer server = new TestServer()) {
            KeyPair key1 = TestSupport.rsaKeyPair();
            KeyPair key2 = TestSupport.rsaKeyPair();
            AtomicInteger calls = new AtomicInteger();
            server.route("/jwks", request -> MockResponse.json(
                    200,
                    TestSupport.jwks("shared-kid", calls.getAndIncrement() == 0 ? key1.getPublic() : key2.getPublic())));

            JwksClient client = new JwksClient(new HttpSupport(5), Clock.systemUTC(), 300);
            String token = TestSupport.signJwt(
                    TestSupport.jwtHeader("shared-kid", "JWT"),
                    Map.of("sub", "user-1"),
                    key2.getPrivate());
            JwtCodec.DecodedJwt decoded = JwtCodec.decode(token);

            assertDoesNotThrow(() -> client.verify(decoded, server.url("/jwks")));
            assertEquals(2, server.requestsTo("/jwks").size());
        }
    }

    @Test
    void rejectsEmptyNullOrNonStringKidBeforeFetchingJwks() throws Exception {
        try (TestServer server = new TestServer()) {
            KeyPair key = TestSupport.rsaKeyPair();
            JwksClient client = new JwksClient(new HttpSupport(5), Clock.systemUTC(), 300);

            for (Object kidValue : new Object[] {"", null, 123}) {
                Map<String, Object> header = new LinkedHashMap<>();
                header.put("alg", "RS256");
                header.put("typ", "JWT");
                header.put("kid", kidValue);
                String token = TestSupport.signJwt(header, Map.of("sub", "user-1"), key.getPrivate());
                JwtCodec.DecodedJwt decoded = JwtCodec.decode(token);
                assertThrows(InvalidToken.class, () -> client.verify(decoded, server.url("/jwks")));
            }
            assertEquals(0, server.requestsTo("/jwks").size());
        }
    }
}
