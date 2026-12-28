package cn.tolim.brainid.oapi.sdk.testsupport;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

import cn.tolim.brainid.oapi.sdk.auth.Auth;
import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.crypto.Json;
import cn.tolim.brainid.oapi.sdk.model.Session;

public final class TestSupport {
    public static final String APP_CODE = "demo-app";
    public static final String CLIENT_ID = "demo-client";
    public static final String CLIENT_SECRET = "demo-secret";
    public static final String REDIRECT_URI = "https://app.example.com/auth/callback";
    public static final String POST_LOGOUT_REDIRECT_URI = "https://app.example.com/after-logout";
    public static final long FIXED_NOW = 1_700_000_000L;
    public static final long SAML_FIXTURE_ISSUE_NOW = 1_798_441_600L;
    public static final String SAML_IDP_ENTITY_ID = "https://auth.example.com/connect/demo-app";
    public static final String SAML_SP_ENTITY_ID = "https://app.example.com/saml/metadata";
    public static final String SAML_ACS_URL = "https://app.example.com/auth/callback";

    private TestSupport() {
    }

    public static Config.Builder configBuilder(String baseUrl) {
        return Config.builder()
                .authBaseUrl(baseUrl)
                .authInternalBaseUrl(baseUrl)
                .appCode(APP_CODE)
                .clientId(CLIENT_ID)
                .clientSecret(CLIENT_SECRET)
                .redirectUri(REDIRECT_URI)
                .postLogoutRedirectUri(POST_LOGOUT_REDIRECT_URI);
    }

    public static Config.Builder configBuilder(TestServer server) {
        return configBuilder(server.baseUrl());
    }

    public static Auth auth(Config config, MutableClock clock) {
        return new Auth(config, clock);
    }

    public static final class MutableClock extends Clock {
        private final AtomicLong seconds;
        private final ZoneId zone;

        public MutableClock(long initialSeconds) {
            this(new AtomicLong(initialSeconds), ZoneOffset.UTC);
        }

        private MutableClock(AtomicLong seconds, ZoneId zone) {
            this.seconds = seconds;
            this.zone = zone;
        }

        public void setSeconds(long value) {
            seconds.set(value);
        }

        public void advanceSeconds(long delta) {
            seconds.addAndGet(delta);
        }

        public long getSeconds() {
            return seconds.get();
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new MutableClock(seconds, zone);
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochSecond(seconds.get());
        }
    }

    public static KeyPair rsaKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static byte[] unsignedBytes(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            byte[] trimmed = new byte[bytes.length - 1];
            System.arraycopy(bytes, 1, trimmed, 0, trimmed.length);
            return trimmed;
        }
        return bytes;
    }

    public static Map<String, Object> jwk(String kid, PublicKey publicKey) {
        RSAPublicKey rsa = (RSAPublicKey) publicKey;
        Map<String, Object> jwk = new LinkedHashMap<>();
        jwk.put("kty", "RSA");
        if (kid != null) {
            jwk.put("kid", kid);
        }
        jwk.put("n", base64Url(unsignedBytes(rsa.getModulus())));
        jwk.put("e", base64Url(unsignedBytes(rsa.getPublicExponent())));
        return jwk;
    }

    public static Map<String, Object> jwks(String kid, PublicKey publicKey) {
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("keys", List.of(jwk(kid, publicKey)));
        return doc;
    }

    public static Map<String, Object> jwtHeader(String kid, String typ) {
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", "RS256");
        if (typ != null) {
            header.put("typ", typ);
        }
        if (kid != null) {
            header.put("kid", kid);
        }
        return header;
    }

    public static String signJwt(Map<String, Object> header, Map<String, Object> payload, PrivateKey privateKey) {
        try {
            String headerPart = base64Url(Json.stringify(header).getBytes(StandardCharsets.UTF_8));
            String payloadPart = base64Url(Json.stringify(payload).getBytes(StandardCharsets.UTF_8));
            String signingInput = headerPart + "." + payloadPart;
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initSign(privateKey);
            signature.update(signingInput.getBytes(StandardCharsets.US_ASCII));
            byte[] signed = signature.sign();
            return signingInput + "." + base64Url(signed);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static Map<String, Object> backchannelEvents() {
        Map<String, Object> events = new LinkedHashMap<>();
        events.put("http://schemas.openid.net/event/backchannel-logout", new LinkedHashMap<>());
        return events;
    }

    public static Map<String, Object> logoutClaims(String jti, long now) {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", "https://auth.example.com/connect/" + APP_CODE);
        claims.put("aud", List.of("other-app", CLIENT_ID));
        claims.put("iat", now);
        claims.put("jti", jti);
        claims.put("sub", "user-1");
        claims.put("sid", "sid-1");
        claims.put("events", backchannelEvents());
        return claims;
    }

    public static Map<String, Object> idTokenClaims(String nonce, long now) {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", "https://auth.example.com/connect/" + APP_CODE);
        claims.put("aud", CLIENT_ID);
        claims.put("sub", "user-1");
        claims.put("sid", "sid-1");
        claims.put("nonce", nonce);
        claims.put("iat", now);
        claims.put("exp", now + 3600);
        claims.put("preferred_username", "alice");
        return claims;
    }

    public static String logoutToken(PrivateKey key, String kid, Map<String, Object> claims) {
        return signJwt(jwtHeader(kid, "logout+jwt"), claims, key);
    }

    public static String idToken(PrivateKey key, String kid, Map<String, Object> claims) {
        return signJwt(jwtHeader(kid, "JWT"), claims, key);
    }

    public static Session newSession(String sessionId, String subject, String sid, String idToken, long now) {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", subject);
        if (sid != null) {
            claims.put("sid", sid);
        }
        return new Session(sessionId, subject, sid, idToken, "access-" + sessionId, "refresh-" + sessionId,
                claims, now, now, now + 18000);
    }

    public static Map<String, Object> jsonObject(String text) {
        return Json.asObject(Json.parse(text));
    }

    public static final class RecordedRequest {
        public final String method;
        public final String path;
        public final String rawQuery;
        public final Map<String, List<String>> headers;
        public final String body;

        public RecordedRequest(String method, String path, String rawQuery,
                        Map<String, List<String>> headers, String body) {
            this.method = method;
            this.path = path;
            this.rawQuery = rawQuery;
            this.headers = headers;
            this.body = body;
        }

        public String header(String name) {
            List<String> values = headers.get(name);
            if (values == null || values.isEmpty()) {
                return null;
            }
            return values.get(0);
        }

        public List<String> headerValues(String name) {
            List<String> values = headers.get(name);
            return values == null ? Collections.emptyList() : values;
        }

        public Map<String, Object> jsonBody() {
            return Json.asObject(Json.parse(body));
        }
    }

    public static final class MockResponse {
        public final int status;
        public final Map<String, String> headers = new LinkedHashMap<>();
        public final String body;

        public MockResponse(int status, String body) {
            this.status = status;
            this.body = body == null ? "" : body;
        }

        public static MockResponse json(int status, Object value) {
            MockResponse response = new MockResponse(status, Json.stringify(value));
            response.headers.put("Content-Type", "application/json");
            return response;
        }

        public static MockResponse text(int status, String body, String contentType) {
            MockResponse response = new MockResponse(status, body);
            if (contentType != null) {
                response.headers.put("Content-Type", contentType);
            }
            return response;
        }

        public MockResponse header(String name, String value) {
            headers.put(name, value);
            return this;
        }
    }

    @FunctionalInterface
    public interface Handler {
        MockResponse handle(RecordedRequest request) throws Exception;
    }

    public static final class TestServer implements AutoCloseable {
        private final HttpServer server;
        private final ExecutorService executor;
        private final Map<String, Handler> routes = new ConcurrentHashMap<>();
        private final List<RecordedRequest> requests = Collections.synchronizedList(new ArrayList<>());

        public TestServer() throws IOException {
            this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            this.executor = Executors.newCachedThreadPool();
            this.server.setExecutor(executor);
            this.server.createContext("/", this::handle);
            this.server.start();
        }

        public void route(String path, Handler handler) {
            routes.put(path, handler);
        }

        public String baseUrl() {
            return "http://127.0.0.1:" + server.getAddress().getPort();
        }

        public String url(String path) {
            return baseUrl() + path;
        }

        public List<RecordedRequest> requests() {
            synchronized (requests) {
                return new ArrayList<>(requests);
            }
        }

        public List<RecordedRequest> requestsTo(String path) {
            List<RecordedRequest> result = new ArrayList<>();
            for (RecordedRequest request : requests()) {
                if (request.path.equals(path)) {
                    result.add(request);
                }
            }
            return result;
        }

        public void clearRequests() {
            requests.clear();
        }

        private void handle(HttpExchange exchange) throws IOException {
            try {
                byte[] bodyBytes = exchange.getRequestBody().readAllBytes();
                Map<String, List<String>> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
                for (Map.Entry<String, List<String>> entry : exchange.getRequestHeaders().entrySet()) {
                    headers.put(entry.getKey(), new ArrayList<>(entry.getValue()));
                }
                String path = exchange.getRequestURI().getPath();
                RecordedRequest recorded = new RecordedRequest(
                        exchange.getRequestMethod(),
                        path,
                        exchange.getRequestURI().getRawQuery(),
                        headers,
                        new String(bodyBytes, StandardCharsets.UTF_8));
                requests.add(recorded);
                Handler handler = routes.get(path);
                MockResponse response;
                if (handler == null) {
                    response = MockResponse.json(404, Map.of("error", "not_found"));
                } else {
                    try {
                        response = handler.handle(recorded);
                    } catch (Exception e) {
                        response = MockResponse.text(500, "handler error: " + e, "text/plain");
                    }
                }
                for (Map.Entry<String, String> entry : response.headers.entrySet()) {
                    exchange.getResponseHeaders().add(entry.getKey(), entry.getValue());
                }
                byte[] out = response.body.getBytes(StandardCharsets.UTF_8);
                if (out.length == 0) {
                    exchange.sendResponseHeaders(response.status, -1);
                } else {
                    exchange.sendResponseHeaders(response.status, out.length);
                    exchange.getResponseBody().write(out);
                }
            } finally {
                exchange.close();
            }
        }

        @Override
        public void close() {
            server.stop(0);
            executor.shutdownNow();
        }
    }
    public static Path fixturePath(String name) {
        return Path.of("..", "contract-fixtures", name);
    }

    public static String readFixture(String name) {
        try {
            return Files.readString(fixturePath(name), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("unable to read fixture " + name, e);
        }
    }

    public static boolean fixturesAvailable() {
        return Files.exists(fixturePath("saml-response-signed.xml"));
    }

    public static Config.Builder samlFixtureConfigBuilder(TestServer server) {
        return Config.builder()
                .authBaseUrl("https://auth.example.com")
                .authInternalBaseUrl(server.baseUrl())
                .appCode(APP_CODE)
                .clientId(CLIENT_ID)
                .clientSecret(CLIENT_SECRET)
                .redirectUri(REDIRECT_URI)
                .postLogoutRedirectUri(POST_LOGOUT_REDIRECT_URI)
                .protocol("saml")
                .samlSpEntityId(SAML_SP_ENTITY_ID)
                .samlAcsUrl(SAML_ACS_URL)
                .samlIdpEntityId(SAML_IDP_ENTITY_ID)
                .samlIdpSsoUrl(SAML_IDP_ENTITY_ID + "/saml/sso");
    }


}
