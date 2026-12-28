package cn.tolim.brainid.oapi.sdk.openapi;

import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MockResponse;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MutableClock;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.RecordedRequest;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.TestServer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.crypto.Json;
import cn.tolim.brainid.oapi.sdk.crypto.UrlCodec;
import cn.tolim.brainid.oapi.sdk.error.InvalidRequest;
import cn.tolim.brainid.oapi.sdk.error.OpenApiError;
import cn.tolim.brainid.oapi.sdk.model.AccessToken;

class OpenApiClientTest {
    private static final String API = "/apis/brainid.tolim.cn/v1";

    private static Map<String, Object> tokenResponse(String token, long expiresIn) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("access_token", token);
        map.put("expires_in", expiresIn);
        map.put("code", "0");
        map.put("msg", "success");
        return map;
    }

    @Test
    void accessTokenFetchCacheExpiryRefreshAndConcurrency() throws Exception {
        try (TestServer server = new TestServer()) {
            AtomicInteger tokenCalls = new AtomicInteger();
            AtomicReference<Long> expiresIn = new AtomicReference<>(7200L);
            server.route(API + "/auth/access_token", request -> {
                int call = tokenCalls.incrementAndGet();
                return MockResponse.json(200, tokenResponse("app-token-" + call, expiresIn.get()));
            });
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            OpenApiClient client = new OpenApiClient(config, clock);
            assertEquals(server.baseUrl() + API, client.getBaseUrl());

            AccessToken first = client.getAccessToken();
            assertEquals("app-token-1", first.getAccessToken());
            assertEquals(7200L, first.getExpiresIn());
            assertEquals(clock.getSeconds() + 7200 - 60, first.getExpiresAtUnix());
            assertEquals(1, tokenCalls.get());
            RecordedRequest request = server.requestsTo(API + "/auth/access_token").get(0);
            assertEquals("POST", request.method);
            assertEquals("application/json", request.header("Content-Type"));
            Map<String, Object> body = request.jsonBody();
            assertEquals(TestSupport.CLIENT_ID, body.get("client_id"));
            assertEquals(TestSupport.CLIENT_SECRET, body.get("client_secret"));
            assertEquals(2, body.size());

            assertEquals("app-token-1", client.getAccessToken().getAccessToken());
            assertEquals(1, tokenCalls.get());
            clock.advanceSeconds(7139);
            assertEquals("app-token-1", client.getAccessToken().getAccessToken());
            assertEquals(1, tokenCalls.get());
            clock.advanceSeconds(1); // now == expiresAt -> expired
            AccessToken second = client.getAccessToken();
            assertEquals("app-token-2", second.getAccessToken());
            assertEquals(2, tokenCalls.get());

            AccessToken forced = client.getAccessToken(true);
            assertEquals("app-token-3", forced.getAccessToken());
            assertEquals(3, tokenCalls.get());

            // expires_in <= 60 uses now + expires_in as cache expiry.
            expiresIn.set(30L);
            AccessToken shortToken = client.getAccessToken(true);
            assertEquals("app-token-4", shortToken.getAccessToken());
            assertEquals(clock.getSeconds() + 30, shortToken.getExpiresAtUnix());
            clock.advanceSeconds(29);
            assertEquals("app-token-4", client.getAccessToken().getAccessToken());
            clock.advanceSeconds(1);
            assertEquals("app-token-5", client.getAccessToken().getAccessToken());

            // Concurrent cache miss fetches only once.
            int callsBefore = tokenCalls.get();
            expiresIn.set(7200L);
            server.route(API + "/auth/access_token", concurrentRequest -> {
                Thread.sleep(120);
                int call = tokenCalls.incrementAndGet();
                return MockResponse.json(200, tokenResponse("concurrent-" + call, 7200L));
            });
            OpenApiClient concurrentClient = new OpenApiClient(config, clock);
            int threads = 8;
            ExecutorService executor = Executors.newFixedThreadPool(threads);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<AccessToken>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return concurrentClient.getAccessToken();
                }));
            }
            start.countDown();
            String expectedToken = null;
            for (Future<AccessToken> future : futures) {
                AccessToken token = future.get(10, TimeUnit.SECONDS);
                if (expectedToken == null) {
                    expectedToken = token.getAccessToken();
                }
                assertEquals(expectedToken, token.getAccessToken());
            }
            executor.shutdownNow();
            assertEquals(callsBefore + 1, tokenCalls.get());
        }
    }

    @Test
    void accessTokenErrorHandlingAndResponseShapes() throws Exception {
        try (TestServer server = new TestServer()) {
            AtomicReference<MockResponse> response = new AtomicReference<>();
            server.route(API + "/auth/access_token", request -> response.get());
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            OpenApiClient client = new OpenApiClient(config, clock);

            response.set(MockResponse.json(200,
                    Map.of("code", "1001", "msg", "invalid client", "access_token", "")));
            OpenApiError businessError = assertThrows(OpenApiError.class, client::getAccessToken);
            assertEquals(200, businessError.getHttpStatus());
            assertEquals("1001", businessError.getCode());
            assertEquals("invalid client", businessError.getMsg());
            assertTrue(businessError.getMessage().contains("invalid client"));
            assertFalse(businessError.getMessage().contains(TestSupport.CLIENT_SECRET));

            response.set(MockResponse.json(200, Map.of("code", "0", "msg", "ok")));
            OpenApiError missingToken = assertThrows(OpenApiError.class, client::getAccessToken);
            assertEquals(200, missingToken.getHttpStatus());
            assertEquals("0", missingToken.getCode());
            assertEquals("ok", missingToken.getMsg());

            response.set(MockResponse.json(200,
                    Map.of("code", "0", "msg", "ok", "access_token", "no-expiry-token")));
            AccessToken defaultExpiry = client.getAccessToken();
            assertEquals("no-expiry-token", defaultExpiry.getAccessToken());
            assertEquals(7200L, defaultExpiry.getExpiresIn());
            assertEquals(clock.getSeconds() + 7200 - 60, defaultExpiry.getExpiresAtUnix());

            response.set(MockResponse.json(200, Map.of(
                    "code", 0, "msg", "ok", "access_token", "numeric-code", "expires_in", "600")));
            AccessToken numericCode = client.getAccessToken(true);
            assertEquals("numeric-code", numericCode.getAccessToken());
            assertEquals(600L, numericCode.getExpiresIn());
            assertEquals(clock.getSeconds() + 540, numericCode.getExpiresAtUnix());

            response.set(MockResponse.json(200, Map.of(
                    "access_token", "code-absent", "expires_in", 300)));
            AccessToken noCode = client.getAccessToken(true);
            assertEquals("code-absent", noCode.getAccessToken());
            assertEquals(300L, noCode.getExpiresIn());

            response.set(MockResponse.json(401, Map.of("code", "401", "msg", "bad credential")));
            OpenApiError httpError = assertThrows(OpenApiError.class, () -> client.getAccessToken(true));
            assertEquals(401, httpError.getHttpStatus());
            assertEquals("401", httpError.getCode());
            assertEquals("bad credential", httpError.getMsg());

            response.set(MockResponse.text(200, "not-json", "text/plain"));
            OpenApiError invalid = assertThrows(OpenApiError.class, () -> client.getAccessToken(true));
            assertEquals(200, invalid.getHttpStatus());
            assertTrue(invalid.getMessage().contains("invalid response"));

            OpenApiClient unreachable = new OpenApiClient(
                    "http://127.0.0.1:1" + API, TestSupport.CLIENT_ID, TestSupport.CLIENT_SECRET, 2, clock);
            OpenApiError network = assertThrows(OpenApiError.class, unreachable::getAccessToken);
            assertEquals(0, network.getHttpStatus());
            assertNotNull(network.getMessage());
        }
    }

    @Test
    void introspectRevokeRenewAndManagementErrors() throws Exception {
        try (TestServer server = new TestServer()) {
            server.route(API + "/auth/access_token",
                    request -> MockResponse.json(200, tokenResponse("app-token-1", 7200)));
            AtomicReference<MockResponse> introspectResponse =
                    new AtomicReference<>(MockResponse.json(200, Map.of(
                            "code", "0", "msg", "ok",
                            "result", Map.of("active", true, "clientId", TestSupport.CLIENT_ID,
                                    "expiresIn", 7000, "expiresAt", "2026-01-01T00:00:00Z"))));
            server.route(API + "/auth/access_token/introspect", request -> introspectResponse.get());
            AtomicReference<MockResponse> revokeResponse =
                    new AtomicReference<>(MockResponse.json(200,
                            Map.of("code", "0", "msg", "ok", "result", true)));
            server.route(API + "/auth/access_token/revoke", request -> revokeResponse.get());
            AtomicReference<MockResponse> renewResponse =
                    new AtomicReference<>(MockResponse.json(200, tokenResponse("renewed-token-1", 3600)));
            server.route(API + "/auth/access_token/renew", request -> renewResponse.get());
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            OpenApiClient client = new OpenApiClient(config, clock);

            Map<String, Object> introspected = client.introspectAccessToken("target-token");
            assertEquals(Boolean.TRUE, introspected.get("active"));
            assertEquals(TestSupport.CLIENT_ID, introspected.get("clientId"));
            RecordedRequest introspectRequest = server.requestsTo(API + "/auth/access_token/introspect").get(0);
            assertEquals("POST", introspectRequest.method);
            assertEquals("app-token-1", introspectRequest.header("x-brainid-access-token"));
            assertEquals("application/json", introspectRequest.header("Content-Type"));
            assertEquals(Map.of("token", "target-token"), introspectRequest.jsonBody());
            assertEquals(1, server.requestsTo(API + "/auth/access_token").size());

            Map<String, Object> introspectedCurrent = client.introspectAccessToken();
            assertEquals(Boolean.TRUE, introspectedCurrent.get("active"));
            RecordedRequest introspectNoToken =
                    server.requestsTo(API + "/auth/access_token/introspect").get(1);
            assertEquals(Map.of(), introspectNoToken.jsonBody());
            assertEquals("app-token-1", introspectNoToken.header("x-brainid-access-token"));

            introspectResponse.set(MockResponse.json(200, Map.of("code", "2001", "msg", "no permission")));
            OpenApiError introspectError = assertThrows(OpenApiError.class,
                    () -> client.introspectAccessToken("target"));
            assertEquals("2001", introspectError.getCode());
            assertEquals("no permission", introspectError.getMsg());
            assertEquals(200, introspectError.getHttpStatus());

            introspectResponse.set(MockResponse.json(500, Map.of("code", "500", "msg", "server")));
            OpenApiError introspectHttp = assertThrows(OpenApiError.class,
                    () -> client.introspectAccessToken("target"));
            assertEquals(500, introspectHttp.getHttpStatus());

            introspectResponse.set(MockResponse.json(200, Map.of("code", "0", "msg", "ok")));
            assertThrows(OpenApiError.class, () -> client.introspectAccessToken("target"));

            introspectResponse.set(MockResponse.json(200, Map.of("code", "0", "result", "not-object")));
            assertThrows(OpenApiError.class, () -> client.introspectAccessToken("target"));

            introspectResponse.set(MockResponse.text(200, "bad", "text/plain"));
            assertThrows(OpenApiError.class, () -> client.introspectAccessToken("target"));

            assertTrue(client.revokeAccessToken("revoke-me"));
            RecordedRequest revokeRequest = server.requestsTo(API + "/auth/access_token/revoke").get(0);
            assertEquals("app-token-1", revokeRequest.header("x-brainid-access-token"));
            assertEquals(Map.of("token", "revoke-me"), revokeRequest.jsonBody());
            revokeResponse.set(MockResponse.json(200, Map.of("code", "0", "msg", "ok", "result", false)));
            assertFalse(client.revokeAccessToken());
            RecordedRequest revokeCurrent = server.requestsTo(API + "/auth/access_token/revoke").get(1);
            assertEquals(Map.of(), revokeCurrent.jsonBody());
            revokeResponse.set(MockResponse.json(200, Map.of("code", "0", "result", false)));
            assertFalse(client.revokeAccessToken("x"));
            revokeResponse.set(MockResponse.json(200, Map.of("code", "3001", "msg", "denied")));
            OpenApiError revokeError = assertThrows(OpenApiError.class, () -> client.revokeAccessToken("x"));
            assertEquals("3001", revokeError.getCode());

            // Renew uses the current app token header, replaces cache and returns new token.
            AccessToken renewed = client.renewAccessToken();
            assertEquals("renewed-token-1", renewed.getAccessToken());
            assertEquals(3600L, renewed.getExpiresIn());
            assertEquals(clock.getSeconds() + 3600 - 60, renewed.getExpiresAtUnix());
            RecordedRequest renewRequest = server.requestsTo(API + "/auth/access_token/renew").get(0);
            assertEquals("POST", renewRequest.method);
            assertEquals("app-token-1", renewRequest.header("x-brainid-access-token"));
            assertEquals(1, server.requestsTo(API + "/auth/access_token").size());
            assertEquals("renewed-token-1", client.getAccessToken().getAccessToken());
            assertEquals(1, server.requestsTo(API + "/auth/access_token").size());

            renewResponse.set(MockResponse.json(200, Map.of("code", "4001", "msg", "cannot renew")));
            OpenApiError renewError = assertThrows(OpenApiError.class, client::renewAccessToken);
            assertEquals("4001", renewError.getCode());
            assertEquals("cannot renew", renewError.getMsg());
            assertEquals("renewed-token-1", client.getAccessToken().getAccessToken());

            // Direct introspect call on a fresh client fetches an app token first.
            introspectResponse.set(MockResponse.json(200, Map.of(
                    "code", "0", "msg", "ok", "result", Map.of("active", true))));
            server.clearRequests();
            OpenApiClient fresh = new OpenApiClient(config, clock);
            fresh.introspectAccessToken("target");
            assertEquals(1, server.requestsTo(API + "/auth/access_token").size());
            assertEquals(1, server.requestsTo(API + "/auth/access_token/introspect").size());
        }
    }

    @Test
    void genericRequestQueryAuthHeadersAndRetry() throws Exception {
        try (TestServer server = new TestServer()) {
            AtomicInteger tokenCalls = new AtomicInteger();
            server.route(API + "/auth/access_token", request -> {
                int call = tokenCalls.incrementAndGet();
                return MockResponse.json(200, tokenResponse("app-token-" + call, 7200));
            });
            server.route(API + "/echo", request -> {
                Map<String, Object> echo = new LinkedHashMap<>();
                echo.put("method", request.method);
                echo.put("path", request.path);
                echo.put("rawQuery", request.rawQuery);
                echo.put("body", request.body);
                echo.put("accessToken", request.header("x-brainid-access-token"));
                echo.put("authorization", request.header("Authorization"));
                echo.put("contentType", request.header("Content-Type"));
                echo.put("accept", request.header("Accept"));
                echo.put("custom", request.header("X-Custom"));
                return MockResponse.json(200, echo);
            });
            server.route(API + "/secure", request -> {
                if ("app-token-1".equals(request.header("x-brainid-access-token"))) {
                    return MockResponse.json(401, Map.of("code", "401", "msg", "expired"));
                }
                return MockResponse.json(200, Map.of("result", "ok"));
            });
            Map<String, Object> stillUnauthorized = new LinkedHashMap<>();
            stillUnauthorized.put("code", "401");
            stillUnauthorized.put("msg", "still unauthorized");
            server.route(API + "/always401", request -> MockResponse.json(401, stillUnauthorized));
            Map<String, Object> notFound = new LinkedHashMap<>();
            notFound.put("code", "404");
            notFound.put("msg", "missing");
            notFound.put("detail", "x");
            server.route(API + "/fail", request -> MockResponse.json(404, notFound));
            server.route(API + "/text", request -> MockResponse.text(200, "plain text", "text/plain"));
            server.route(API + "/empty", request -> MockResponse.text(200, "", "text/plain"));
            server.route(API + "/array", request -> MockResponse.text(200, "[1,2,3]", "application/json"));
            server.route(API + "/absolute", request -> MockResponse.json(200,
                    Map.of("abs", true, "rawQuery", request.rawQuery)));
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).build();
            OpenApiClient client = new OpenApiClient(config, clock);
            client.getAccessToken();

            Map<String, Object> query = new LinkedHashMap<>();
            query.put("s", "hello world");
            query.put("n", 42);
            query.put("b", true);
            query.put("list", List.of("x", "y"));
            query.put("skip", null);
            Object echoResult = client.request("GET", "/echo", query, null);
            Map<String, Object> echo = Json.asObject(echoResult);
            assertEquals("GET", echo.get("method"));
            assertEquals(API + "/echo", echo.get("path"));
            assertEquals("app-token-1", echo.get("accessToken"));
            assertNull(echo.get("authorization"));
            assertNull(echo.get("contentType"));
            Map<String, String> parsedQuery = UrlCodec.parseForm((String) echo.get("rawQuery"));
            assertEquals("hello world", parsedQuery.get("s"));
            assertEquals("42", parsedQuery.get("n"));
            assertEquals("true", parsedQuery.get("b"));
            assertEquals("y", parsedQuery.get("list"));
            assertFalse(parsedQuery.containsKey("skip"));
            String rawQuery = (String) echo.get("rawQuery");
            assertTrue(rawQuery.contains("list=x"));
            assertTrue(rawQuery.contains("list=y"));
            assertFalse(rawQuery.contains("skip"));

            // Relative path without leading slash also joins with a single slash.
            Map<String, Object> noSlash = Json.asObject(client.request("GET", "echo"));
            assertEquals(API + "/echo", noSlash.get("path"));

            // 401 on app auth forces a token refresh and retries exactly once.
            Object secure = client.request("GET", "/secure");
            assertEquals("ok", Json.asObject(secure).get("result"));
            assertEquals(2, server.requestsTo(API + "/secure").size());
            assertEquals(2, tokenCalls.get());

            // Persistent 401 throws OpenApiError after one retry and includes response body.
            OpenApiError always401 = assertThrows(OpenApiError.class,
                    () -> client.request("GET", "/always401"));
            assertEquals(401, always401.getHttpStatus());
            assertEquals("401", always401.getCode());
            assertEquals("still unauthorized", always401.getMsg());
            assertEquals("{\"code\":\"401\",\"msg\":\"still unauthorized\"}", always401.getResponseBody());
            assertEquals(2, server.requestsTo(API + "/always401").size());
            assertEquals(3, tokenCalls.get());

            // auth=user sends bearer token and no app token.
            Map<String, Object> userEcho = Json.asObject(client.request("GET", "/echo", null, null,
                    null, "user", "user-jwt-1"));
            assertEquals("Bearer user-jwt-1", userEcho.get("authorization"));
            assertNull(userEcho.get("accessToken"));
            assertThrows(InvalidRequest.class, () -> client.request("GET", "/echo", null, null,
                    null, "user", ""));
            assertThrows(InvalidRequest.class, () -> client.request("GET", "/echo", null, null,
                    null, "unknown", null));

            // auth=none sends no auth headers even if bearer token provided.
            Map<String, Object> noneEcho = Json.asObject(client.request("GET", "/echo", null, null,
                    null, "none", "ignored"));
            assertNull(noneEcho.get("authorization"));
            assertNull(noneEcho.get("accessToken"));

            // JSON body and case-insensitive custom header overrides.
            Map<String, String> customHeaders = new LinkedHashMap<>();
            customHeaders.put("content-type", "application/vnd.custom+json");
            customHeaders.put("X-Custom", "yes");
            customHeaders.put("accept", "text/plain");
            Map<String, Object> jsonBody = new LinkedHashMap<>();
            jsonBody.put("a", 1);
            Map<String, Object> postEcho = Json.asObject(client.request("POST", "/echo", null, jsonBody,
                    customHeaders, "app", null));
            assertEquals("POST", postEcho.get("method"));
            assertEquals("{\"a\":1}", postEcho.get("body"));
            assertEquals("application/vnd.custom+json", postEcho.get("contentType"));
            assertEquals("text/plain", postEcho.get("accept"));
            assertEquals("yes", postEcho.get("custom"));
            assertEquals("app-token-3", postEcho.get("accessToken"));

            // Absolute URL support and query merging.
            Map<String, Object> absolute = Json.asObject(client.request("GET",
                    server.url(API + "/absolute") + "?x=1", Map.of("y", "2"), null));
            assertEquals(Boolean.TRUE, absolute.get("abs"));
            Map<String, String> absQuery = UrlCodec.parseForm((String) absolute.get("rawQuery"));
            assertEquals("1", absQuery.get("x"));
            assertEquals("2", absQuery.get("y"));

            // Non-JSON, empty, JSON array responses.
            assertEquals("plain text", client.request("GET", "/text", null, null, null, "none", null));
            assertEquals("", client.request("GET", "/empty", null, null, null, "none", null));
            Object array = client.request("GET", "/array", null, null, null, "none", null);
            assertInstanceOf(List.class, array);
            assertEquals(3, ((List<?>) array).size());

            // Non-2xx error includes status and response body.
            OpenApiError fail = assertThrows(OpenApiError.class,
                    () -> client.request("GET", "/fail", null, null, null, "none", null));
            assertEquals(404, fail.getHttpStatus());
            assertEquals("404", fail.getCode());
            assertEquals("missing", fail.getMsg());
            assertEquals("{\"code\":\"404\",\"msg\":\"missing\",\"detail\":\"x\"}", fail.getResponseBody());

            // Network failure maps to OpenApiError.
            OpenApiClient unreachable = new OpenApiClient(
                    "http://127.0.0.1:1" + API, TestSupport.CLIENT_ID, TestSupport.CLIENT_SECRET, 2, clock);
            OpenApiError network = assertThrows(OpenApiError.class,
                    () -> unreachable.request("GET", "/echo", null, null, null, "none", null));
            assertEquals(0, network.getHttpStatus());
        }
    }
}
