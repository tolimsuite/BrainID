package cn.tolim.brainid.oapi.sdk.adapter;

import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MockResponse;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MutableClock;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.TestServer;
import com.sun.net.httpserver.HttpServer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.Ordered;
import org.springframework.core.env.MapPropertySource;

import cn.tolim.brainid.oapi.sdk.auth.Auth;
import cn.tolim.brainid.oapi.sdk.autoconfigure.AutoConfiguration;
import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.crypto.UrlCodec;
import cn.tolim.brainid.oapi.sdk.model.AuthenticatedPrincipal;
import cn.tolim.brainid.oapi.sdk.model.PendingLogin;
import cn.tolim.brainid.oapi.sdk.model.Session;
import cn.tolim.brainid.oapi.sdk.store.InMemoryPendingLoginStore;
import cn.tolim.brainid.oapi.sdk.store.PendingLoginStore;

class AdapterTest {
    private static final class PendingCapture implements PendingLoginStore {
        private final InMemoryPendingLoginStore delegate;
        volatile PendingLogin last;

        PendingCapture(MutableClock clock) {
            delegate = new InMemoryPendingLoginStore(clock);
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

    private static final class Fixture implements AutoCloseable {
        final TestServer authServer;
        final KeyPair keyPair;
        final MutableClock clock;
        final PendingCapture pendingCapture;
        final Config config;
        final Auth auth;

        Fixture() throws IOException {
            authServer = new TestServer();
            keyPair = TestSupport.rsaKeyPair();
            clock = new MutableClock(TestSupport.FIXED_NOW);
            pendingCapture = new PendingCapture(clock);
            authServer.route("/connect/demo-app/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", keyPair.getPublic())));
            authServer.route("/connect/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", keyPair.getPublic())));
            config = TestSupport.configBuilder(authServer).build();
            auth = Auth.builder(config)
                    .pendingLoginStore(pendingCapture)
                    .clock(clock)
                    .build();
            authServer.route("/connect/demo-app/token", request -> {
                PendingLogin pending = pendingCapture.last;
                Map<String, Object> claims = new LinkedHashMap<>();
                claims.put("iss", config.getIssuer());
                claims.put("aud", TestSupport.CLIENT_ID);
                claims.put("sub", "user-1");
                claims.put("sid", "sid-1");
                claims.put("nonce", pending.getNonce());
                claims.put("iat", clock.getSeconds());
                claims.put("exp", clock.getSeconds() + 3600);
                String idToken = TestSupport.idToken(keyPair.getPrivate(), "k1", claims);
                Map<String, Object> response = new LinkedHashMap<>();
                response.put("id_token", idToken);
                response.put("access_token", "access-adapter");
                response.put("expires_in", 1800);
                return MockResponse.json(200, response);
            });
        }

        String logoutToken(String jti, String sid) {
            Map<String, Object> claims = new LinkedHashMap<>();
            claims.put("iss", config.getIssuer());
            claims.put("aud", List.of(TestSupport.CLIENT_ID));
            claims.put("iat", clock.getSeconds());
            claims.put("jti", jti);
            claims.put("sub", "user-1");
            if (sid != null) {
                claims.put("sid", sid);
            }
            claims.put("events", TestSupport.backchannelEvents());
            return TestSupport.logoutToken(keyPair.getPrivate(), "k1", claims);
        }

        @Override
        public void close() {
            authServer.close();
        }
    }

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private static HttpRequest.Builder req(String url) {
        return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(5));
    }

    private static HttpResponse<String> send(HttpRequest request) throws Exception {
        return HTTP.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static String sessionIdFromSetCookie(String setCookie) {
        assertNotNull(setCookie);
        int start = setCookie.indexOf('=') + 1;
        int end = setCookie.indexOf(';');
        return setCookie.substring(start, end);
    }

    @Test
    void jdkHttpHandlerRoutesAllEndpoints() throws Exception {
        try (Fixture fixture = new Fixture()) {
            HttpServer app = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            app.createContext("/", new HttpHandler(fixture.auth));
            app.setExecutor(Executors.newCachedThreadPool());
            app.start();
            try {
                String appBase = "http://127.0.0.1:" + app.getAddress().getPort();

                // Login redirect with URL-decoded redirect_after.
                HttpResponse<String> login = send(req(appBase
                        + "/auth/login?redirect_after=%2Fdash%3Fa%3D1%26b%3D2").GET().build());
                assertEquals(302, login.statusCode());
                String loginLocation = login.headers().firstValue("Location").orElseThrow();
                assertTrue(loginLocation.startsWith(fixture.authServer.baseUrl()
                        + "/connect/demo-app/authorize?"));
                assertEquals("no-store", login.headers().firstValue("Cache-Control").orElse(null));
                Map<String, String> loginQuery = UrlCodec.parseForm(URI.create(loginLocation).getRawQuery());
                assertEquals("code", loginQuery.get("response_type"));
                assertEquals(TestSupport.CLIENT_ID, loginQuery.get("client_id"));
                assertEquals("/dash?a=1&b=2", fixture.pendingCapture.last.getRedirectAfter());
                String state = loginQuery.get("state");
                String loginStateCookie = login.headers().firstValue("Set-Cookie").orElseThrow();
                assertTrue(loginStateCookie.startsWith("brainid_login_state=" + state));
                assertTrue(loginStateCookie.contains("HttpOnly"));
                assertTrue(loginStateCookie.contains("SameSite=Lax"));
                assertTrue(loginStateCookie.contains("Max-Age=600"));

                // Callback failure -> 400 JSON.
                HttpResponse<String> badCallback = send(req(appBase
                        + "/auth/callback?code=c&state=unknown").GET().build());
                assertEquals(400, badCallback.statusCode());
                assertEquals("application/json",
                        badCallback.headers().firstValue("Content-Type").orElse(null));
                assertEquals("no-store", badCallback.headers().firstValue("Cache-Control").orElse(null));
                Map<String, Object> badBody = TestSupport.jsonObject(badCallback.body());
                assertNotNull(badBody.get("error"));

                HttpResponse<String> errorCallback = send(req(appBase
                        + "/auth/callback?error=access_denied&error_description=nope&state=" + state)
                        .GET().build());
                assertEquals(400, errorCallback.statusCode());
                assertTrue(String.valueOf(TestSupport.jsonObject(errorCallback.body()).get("error_description"))
                        .contains("access_denied"));

                // Start a new login; a cross-browser callback without the state cookie is rejected.
                HttpResponse<String> login2 = send(req(appBase + "/auth/login?redirect_after=%2Fwelcome")
                        .GET().build());
                Map<String, String> login2Query = UrlCodec.parseForm(
                        URI.create(login2.headers().firstValue("Location").orElseThrow()).getRawQuery());
                String state2 = login2Query.get("state");
                String stateCookie2 = login2.headers().firstValue("Set-Cookie").orElseThrow();
                HttpResponse<String> crossBrowser = send(req(appBase
                        + "/auth/callback?code=adapter-code&state=" + UrlCodec.encode(state2)).GET().build());
                assertEquals(400, crossBrowser.statusCode());

                // A fresh login with the matching state cookie succeeds.
                HttpResponse<String> login2b = send(req(appBase + "/auth/login?redirect_after=%2Fwelcome")
                        .GET().build());
                Map<String, String> login2bQuery = UrlCodec.parseForm(
                        URI.create(login2b.headers().firstValue("Location").orElseThrow()).getRawQuery());
                String state2b = login2bQuery.get("state");
                String stateCookie2b = login2b.headers().firstValue("Set-Cookie").orElseThrow();
                HttpResponse<String> callback = send(req(appBase
                        + "/auth/callback?code=adapter-code&state=" + UrlCodec.encode(state2b))
                        .header("Cookie", stateCookie2b).GET().build());
                assertEquals(302, callback.statusCode());
                assertEquals("/welcome", callback.headers().firstValue("Location").orElse(null));
                assertEquals("no-store", callback.headers().firstValue("Cache-Control").orElse(null));
                String setCookie = callback.headers().firstValue("Set-Cookie").orElseThrow();
                assertTrue(setCookie.startsWith("brainid_session="));
                assertTrue(setCookie.contains("; Path=/; Max-Age=18000; HttpOnly; SameSite=Lax"));
                assertFalse(setCookie.contains("Secure"));
                assertTrue(callback.headers().allValues("Set-Cookie").stream()
                        .anyMatch(value -> value.startsWith("brainid_login_state=;")));
                assertNotNull(stateCookie2);
                assertTrue(stateCookie2.startsWith("brainid_login_state="));
                String sessionId = sessionIdFromSetCookie(setCookie);

                // Session check via cookie.
                HttpResponse<String> sessionCheck = send(req(appBase + "/auth/session-check")
                        .header("Cookie", "brainid_session=" + sessionId).GET().build());
                assertEquals(200, sessionCheck.statusCode());
                assertEquals("no-store", sessionCheck.headers().firstValue("Cache-Control").orElse(null));
                Map<String, Object> checkBody = TestSupport.jsonObject(sessionCheck.body());
                assertEquals(Boolean.TRUE, checkBody.get("authenticated"));
                assertEquals("user-1", checkBody.get("subject"));
                assertEquals("sid-1", checkBody.get("sid"));
                assertEquals(sessionId, checkBody.get("session_id"));

                HttpResponse<String> unauthCheck = send(req(appBase + "/auth/session-check").GET().build());
                assertEquals(401, unauthCheck.statusCode());
                assertEquals(Map.of("authenticated", false), TestSupport.jsonObject(unauthCheck.body()));

                // POST callback with form body (GET/POST callback route).
                HttpResponse<String> login3 = send(req(appBase + "/auth/login?redirect_after=%2Fposted")
                        .GET().build());
                Map<String, String> login3Query = UrlCodec.parseForm(
                        URI.create(login3.headers().firstValue("Location").orElseThrow()).getRawQuery());
                String state3 = login3Query.get("state");
                HttpResponse<String> postCallback = send(req(appBase + "/auth/callback")
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .header("Cookie", "brainid_login_state=" + state3)
                        .POST(HttpRequest.BodyPublishers.ofString(
                                "code=posted-code&state=" + UrlCodec.encode(state3)))
                        .build());
                assertEquals(302, postCallback.statusCode());
                assertEquals("/posted", postCallback.headers().firstValue("Location").orElse(null));
                assertTrue(postCallback.headers().firstValue("Set-Cookie").orElseThrow()
                        .startsWith("brainid_session="));
                assertTrue(postCallback.headers().firstValue("Set-Cookie").orElseThrow()
                        .contains("HttpOnly; SameSite=Lax"));

                // Logout notification raw JWT -> 200 and invalidates session.
                String notificationToken = fixture.logoutToken("adapter-jti-1", "sid-1");
                HttpResponse<String> notification = send(req(appBase
                        + "/logout/connect/back-channel/demo-app")
                        .header("Content-Type", "application/jwt")
                        .POST(HttpRequest.BodyPublishers.ofString(notificationToken)).build());
                assertEquals(200, notification.statusCode());
                assertEquals("application/json",
                        notification.headers().firstValue("Content-Type").orElse(null));
                assertEquals("no-store", notification.headers().firstValue("Cache-Control").orElse(null));
                assertEquals(Boolean.TRUE, TestSupport.jsonObject(notification.body()).get("ok"));
                HttpResponse<String> afterNotification = send(req(appBase + "/auth/session-check")
                        .header("Cookie", "brainid_session=" + sessionId).GET().build());
                assertEquals(401, afterNotification.statusCode());

                // Duplicate notification remains 200.
                HttpResponse<String> duplicate = send(req(appBase
                        + "/logout/connect/back-channel/demo-app")
                        .header("Content-Type", "application/jwt")
                        .POST(HttpRequest.BodyPublishers.ofString(notificationToken)).build());
                assertEquals(200, duplicate.statusCode());
                assertEquals(Boolean.TRUE, TestSupport.jsonObject(duplicate.body()).get("duplicate"));

                // Notification wrong method -> 405 with Allow: POST.
                HttpResponse<String> notificationGet = send(req(appBase
                        + "/logout/connect/back-channel/demo-app").GET().build());
                assertEquals(405, notificationGet.statusCode());
                assertEquals("POST", notificationGet.headers().firstValue("Allow").orElse(null));

                // Local logout with session cookie.
                fixture.auth.getSessionStore().save(TestSupport.newSession("local-session", "user-2",
                        "sid-2", "id-token-local", fixture.clock.getSeconds()));
                HttpResponse<String> localLogout = send(req(appBase + "/logout")
                        .header("Cookie", "brainid_session=local-session").GET().build());
                assertEquals(302, localLogout.statusCode());
                String logoutLocation = localLogout.headers().firstValue("Location").orElseThrow();
                assertTrue(logoutLocation.startsWith(fixture.authServer.baseUrl() + "/connect/logout?"));
                Map<String, String> logoutQuery = UrlCodec.parseForm(URI.create(logoutLocation).getRawQuery());
                assertEquals("id-token-local", logoutQuery.get("id_token_hint"));
                assertEquals(TestSupport.CLIENT_ID, logoutQuery.get("client_id"));
                assertEquals(TestSupport.POST_LOGOUT_REDIRECT_URI, logoutQuery.get("post_logout_redirect_uri"));
                assertEquals("brainid_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax",
                        localLogout.headers().firstValue("Set-Cookie").orElseThrow());
                assertEquals("no-store", localLogout.headers().firstValue("Cache-Control").orElse(null));
                assertNull(fixture.auth.getSessionStore().findById("local-session"));

                // Local logout without session.
                HttpResponse<String> localLogoutNoSession = send(req(appBase + "/logout").POST(
                        HttpRequest.BodyPublishers.noBody()).build());
                assertEquals(302, localLogoutNoSession.statusCode());
                assertEquals(fixture.authServer.baseUrl() + "/connect/logout",
                        localLogoutNoSession.headers().firstValue("Location").orElseThrow());
                assertTrue(localLogoutNoSession.headers().firstValue("Set-Cookie").orElseThrow()
                        .startsWith("brainid_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax"));

                // Wrong methods and unknown paths.
                HttpResponse<String> loginPost = send(req(appBase + "/auth/login").POST(
                        HttpRequest.BodyPublishers.noBody()).build());
                assertEquals(405, loginPost.statusCode());
                assertEquals("GET", loginPost.headers().firstValue("Allow").orElse(null));
                HttpResponse<String> logoutPut = send(req(appBase + "/logout").PUT(
                        HttpRequest.BodyPublishers.noBody()).build());
                assertEquals(405, logoutPut.statusCode());
                assertEquals("GET, POST", logoutPut.headers().firstValue("Allow").orElse(null));
                HttpResponse<String> sessionPut = send(req(appBase + "/auth/session-check").PUT(
                        HttpRequest.BodyPublishers.noBody()).build());
                assertEquals(405, sessionPut.statusCode());
                assertEquals("GET, POST", sessionPut.headers().firstValue("Allow").orElse(null));
                HttpResponse<String> unknown = send(req(appBase + "/unknown").GET().build());
                assertEquals(404, unknown.statusCode());
                assertEquals("application/json", unknown.headers().firstValue("Content-Type").orElse(null));
                assertEquals("no-store", unknown.headers().firstValue("Cache-Control").orElse(null));
                assertEquals("not_found", TestSupport.jsonObject(unknown.body()).get("error"));

                // Body size limit through the JDK handler (reads bounded body and returns 400).
                byte[] huge = new byte[128 * 1024 + 5];
                java.util.Arrays.fill(huge, (byte) 'a');
                HttpResponse<String> tooLarge = send(req(appBase + "/logout/connect/back-channel/demo-app")
                        .header("Content-Type", "application/jwt")
                        .POST(HttpRequest.BodyPublishers.ofByteArray(huge)).build());
                assertEquals(400, tooLarge.statusCode());
                assertEquals("body too large", TestSupport.jsonObject(tooLarge.body()).get("error_description"));
            } finally {
                app.stop(0);
            }
        }
    }

    @Test
    void jdkHandlerAndServletFilterHandleFormPostCallback() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(TestSupport.FIXED_NOW);
            Config config = TestSupport.configBuilder(server).protocol("form").build();
            Auth auth = TestSupport.auth(config, clock);
            HttpServer app = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            app.createContext("/", new HttpHandler(auth));
            app.setExecutor(Executors.newCachedThreadPool());
            app.start();
            try {
                String appBase = "http://127.0.0.1:" + app.getAddress().getPort();
                String formState = auth.startLogin().getState();
                HttpResponse<String> callback = send(req(appBase + "/auth/callback")
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .header("Cookie", "brainid_login_state=" + formState)
                        .POST(HttpRequest.BodyPublishers.ofString(
                                "username=formuser&password=formsecret&dept=ops"))
                        .build());
                assertEquals(302, callback.statusCode());
                assertEquals("/", callback.headers().firstValue("Location").orElse(null));
                String setCookie = callback.headers().firstValue("Set-Cookie").orElseThrow();
                assertTrue(setCookie.startsWith("brainid_session="));
                String sessionId = sessionIdFromSetCookie(setCookie);
                HttpResponse<String> check = send(req(appBase + "/auth/session-check")
                        .header("Cookie", "brainid_session=" + sessionId).GET().build());
                assertEquals(200, check.statusCode());
                Map<String, Object> checkBody = TestSupport.jsonObject(check.body());
                assertEquals("formuser", checkBody.get("subject"));
                Session session = auth.authenticateSession(sessionId);
                assertNotNull(session);
                assertFalse(session.getClaims().containsKey("password"));
                assertFalse(session.getClaims().containsValue("formsecret"));
            } finally {
                app.stop(0);
            }

            ServletFilter filter = new ServletFilter(auth);
            MockedServlet post = new MockedServlet();
            post.method = "POST";
            post.uri = "/auth/callback";
            post.requestHeaders.put("Content-Type", List.of("application/x-www-form-urlencoded"));
            post.requestHeaders.put("Cookie",
                    List.of("brainid_login_state=" + auth.startLogin().getState()));
            post.body = "username=servletuser&password=servletsecret&dept=eng"
                    .getBytes(StandardCharsets.UTF_8);
            filter.doFilter(post.request(), post.response(), (req, res) -> post.chainCalled = true);
            assertEquals(302, post.status);
            assertFalse(post.chainCalled);
            assertEquals("/", post.responseHeader("Location"));
            String servletCookie = post.responseHeader("Set-Cookie");
            assertTrue(servletCookie.startsWith("brainid_session="));
            String servletSessionId = sessionIdFromSetCookie(servletCookie);
            Session servletSession = auth.authenticateSession(servletSessionId);
            assertNotNull(servletSession);
            assertEquals("servletuser", servletSession.getSubject());
            assertFalse(servletSession.getClaims().containsKey("password"));
            assertFalse(servletSession.getClaims().containsValue("servletsecret"));

            MockedServlet servletCheck = new MockedServlet();
            servletCheck.uri = "/auth/session-check";
            servletCheck.requestHeaders.put("Cookie", List.of("brainid_session=" + servletSessionId));
            filter.doFilter(servletCheck.request(), servletCheck.response(),
                    (req, res) -> servletCheck.chainCalled = true);
            assertEquals(200, servletCheck.status);
            assertEquals("servletuser",
                    TestSupport.jsonObject(servletCheck.responseBody()).get("subject"));
        }
    }

    // ---- Servlet filter mocks ----

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == short.class) {
            return (short) 0;
        }
        if (type == byte.class) {
            return (byte) 0;
        }
        return null;
    }

    private static final class MockedServlet {
        String method = "GET";
        String uri = "/";
        String contextPath = "";
        String queryString;
        final Map<String, List<String>> requestHeaders = new LinkedHashMap<>();
        final Map<String, Object> attributes = new LinkedHashMap<>();
        byte[] body = new byte[0];
        int status;
        final Map<String, List<String>> responseHeaders = new LinkedHashMap<>();
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        boolean chainCalled;

        HttpServletRequest request() {
            InvocationHandler handler = (proxy, method, args) -> {
                switch (method.getName()) {
                    case "getMethod":
                        return this.method;
                    case "getRequestURI":
                        return uri;
                    case "getContextPath":
                        return contextPath;
                    case "getQueryString":
                        return queryString;
                    case "getHeaderNames":
                        return Collections.enumeration(requestHeaders.keySet());
                    case "getHeaders": {
                        List<String> values = requestHeaders.get((String) args[0]);
                        if (values == null) {
                            for (Map.Entry<String, List<String>> entry : requestHeaders.entrySet()) {
                                if (entry.getKey().equalsIgnoreCase((String) args[0])) {
                                    values = entry.getValue();
                                    break;
                                }
                            }
                        }
                        return Collections.enumeration(values == null ? List.of() : values);
                    }
                    case "getHeader": {
                        List<String> values = requestHeaders.get((String) args[0]);
                        if (values == null) {
                            for (Map.Entry<String, List<String>> entry : requestHeaders.entrySet()) {
                                if (entry.getKey().equalsIgnoreCase((String) args[0])) {
                                    values = entry.getValue();
                                    break;
                                }
                            }
                        }
                        return values == null || values.isEmpty() ? null : values.get(0);
                    }
                    case "getInputStream": {
                        ByteArrayInputStream input = new ByteArrayInputStream(body);
                        return new ServletInputStream() {
                            @Override
                            public int read() {
                                return input.read();
                            }

                            @Override
                            public boolean isFinished() {
                                return input.available() == 0;
                            }

                            @Override
                            public boolean isReady() {
                                return true;
                            }

                            @Override
                            public void setReadListener(ReadListener readListener) {
                            }
                        };
                    }
                    case "setAttribute":
                        attributes.put((String) args[0], args[1]);
                        return null;
                    case "getAttribute":
                        return attributes.get(args[0]);
                    case "equals":
                        return proxy == args[0];
                    case "hashCode":
                        return System.identityHashCode(proxy);
                    case "toString":
                        return "MockHttpServletRequest";
                    default:
                        return defaultValue(method.getReturnType());
                }
            };
            return (HttpServletRequest) Proxy.newProxyInstance(
                    HttpServletRequest.class.getClassLoader(),
                    new Class<?>[]{HttpServletRequest.class},
                    handler);
        }

        HttpServletResponse response() {
            InvocationHandler handler = (proxy, method, args) -> {
                switch (method.getName()) {
                    case "setStatus":
                        status = (Integer) args[0];
                        return null;
                    case "setHeader":
                    case "addHeader": {
                        String name = (String) args[0];
                        String value = (String) args[1];
                        responseHeaders.computeIfAbsent(name, key -> new ArrayList<>()).add(value);
                        return null;
                    }
                    case "setContentLength":
                        return null;
                    case "getOutputStream":
                        return new ServletOutputStream() {
                            @Override
                            public void write(int b) {
                                output.write(b);
                            }

                            @Override
                            public boolean isReady() {
                                return true;
                            }

                            @Override
                            public void setWriteListener(WriteListener writeListener) {
                            }
                        };
                    case "flushBuffer":
                        return null;
                    case "equals":
                        return proxy == args[0];
                    case "hashCode":
                        return System.identityHashCode(proxy);
                    case "toString":
                        return "MockHttpServletResponse";
                    default:
                        return defaultValue(method.getReturnType());
                }
            };
            return (HttpServletResponse) Proxy.newProxyInstance(
                    HttpServletResponse.class.getClassLoader(),
                    new Class<?>[]{HttpServletResponse.class},
                    handler);
        }

        String responseHeader(String name) {
            List<String> values = responseHeaders.get(name);
            if (values == null) {
                for (Map.Entry<String, List<String>> entry : responseHeaders.entrySet()) {
                    if (entry.getKey().equalsIgnoreCase(name)) {
                        values = entry.getValue();
                        break;
                    }
                }
            }
            return values == null || values.isEmpty() ? null : values.get(0);
        }

        String responseBody() {
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void servletFilterRoutesInjectsSessionAndProtectsPrefixes() throws Exception {
        try (Fixture fixture = new Fixture()) {
            ServletFilter filter = new ServletFilter(fixture.auth,
                    List.of("/protected", "/admin"));
            // Login route interception.
            MockedServlet login = new MockedServlet();
            login.method = "GET";
            login.uri = "/auth/login";
            login.queryString = "redirect_after=%2Fdash";
            filter.doFilter(login.request(), login.response(), (req, res) -> login.chainCalled = true);
            assertEquals(302, login.status);
            assertFalse(login.chainCalled);
            assertTrue(login.responseHeader("Location").startsWith(
                    fixture.authServer.baseUrl() + "/connect/demo-app/authorize?"));
            assertEquals("no-store", login.responseHeader("Cache-Control"));

            // Callback route sets cookie and redirects.
            String state = fixture.pendingCapture.last.getState();
            assertEquals("brainid_login_state=" + state,
                    login.responseHeader("Set-Cookie").split(";", 2)[0]);
            MockedServlet callback = new MockedServlet();
            callback.method = "GET";
            callback.uri = "/auth/callback";
            callback.queryString = "code=servlet-code&state=" + UrlCodec.encode(state);
            callback.requestHeaders.put("Cookie", List.of("brainid_login_state=" + state));
            filter.doFilter(callback.request(), callback.response(), (req, res) -> callback.chainCalled = true);
            assertEquals(302, callback.status);
            assertFalse(callback.chainCalled);
            assertEquals("/dash", callback.responseHeader("Location"));
            String cookie = callback.responseHeader("Set-Cookie");
            assertTrue(cookie.startsWith("brainid_session="));
            assertTrue(cookie.contains("; Path=/; Max-Age=18000; HttpOnly; SameSite=Lax"));
            String sessionId = sessionIdFromSetCookie(cookie);

            // Session check via filter with cookie.
            MockedServlet check = new MockedServlet();
            check.method = "GET";
            check.uri = "/auth/session-check";
            check.requestHeaders.put("Cookie", List.of("brainid_session=" + sessionId));
            filter.doFilter(check.request(), check.response(), (req, res) -> check.chainCalled = true);
            assertEquals(200, check.status);
            assertFalse(check.chainCalled);
            assertEquals(Boolean.TRUE, TestSupport.jsonObject(check.responseBody()).get("authenticated"));

            // Logout notification route (POST + body) through the filter.
            MockedServlet notification = new MockedServlet();
            notification.method = "POST";
            notification.uri = "/logout/connect/back-channel/demo-app";
            notification.requestHeaders.put("Content-Type", List.of("application/jwt"));
            notification.body = fixture.logoutToken("servlet-jti", "sid-1").getBytes(StandardCharsets.UTF_8);
            filter.doFilter(notification.request(), notification.response(),
                    (req, res) -> notification.chainCalled = true);
            assertEquals(200, notification.status);
            assertFalse(notification.chainCalled);
            assertEquals(Boolean.TRUE, TestSupport.jsonObject(notification.responseBody()).get("ok"));

            // Session check now 401 after notification deleted it.
            MockedServlet afterNotification = new MockedServlet();
            afterNotification.uri = "/auth/session-check";
            afterNotification.requestHeaders.put("Cookie", List.of("brainid_session=" + sessionId));
            filter.doFilter(afterNotification.request(), afterNotification.response(),
                    (req, res) -> afterNotification.chainCalled = true);
            assertEquals(401, afterNotification.status);

            // Non-target path passes through with null attributes.
            MockedServlet publicRequest = new MockedServlet();
            publicRequest.uri = "/public/page";
            filter.doFilter(publicRequest.request(), publicRequest.response(),
                    (req, res) -> publicRequest.chainCalled = true);
            assertTrue(publicRequest.chainCalled);
            assertTrue(publicRequest.attributes.containsKey(ServletFilter.SESSION_ATTRIBUTE));
            assertNull(publicRequest.attributes.get(ServletFilter.SESSION_ATTRIBUTE));
            assertNull(publicRequest.attributes.get(ServletFilter.PRINCIPAL_ATTRIBUTE));

            // Protected prefix without credentials returns 401.
            MockedServlet protectedRequest = new MockedServlet();
            protectedRequest.uri = "/protected/page";
            filter.doFilter(protectedRequest.request(), protectedRequest.response(),
                    (req, res) -> protectedRequest.chainCalled = true);
            assertEquals(401, protectedRequest.status);
            assertFalse(protectedRequest.chainCalled);
            assertEquals("no-store", protectedRequest.responseHeader("Cache-Control"));
            assertEquals("application/json", protectedRequest.responseHeader("Content-Type"));
            assertEquals("unauthorized",
                    TestSupport.jsonObject(protectedRequest.responseBody()).get("error"));

            // Protected prefix with a valid session passes through and injects Session attribute.
            fixture.auth.getSessionStore().save(TestSupport.newSession("servlet-session", "user-s",
                    "sid-s", "id-s", fixture.clock.getSeconds()));
            MockedServlet protectedAuthed = new MockedServlet();
            protectedAuthed.uri = "/protected/page";
            protectedAuthed.requestHeaders.put("Cookie", List.of("brainid_session=servlet-session"));
            filter.doFilter(protectedAuthed.request(), protectedAuthed.response(),
                    (req, res) -> protectedAuthed.chainCalled = true);
            assertTrue(protectedAuthed.chainCalled);
            Session injected = (Session) protectedAuthed.attributes.get(ServletFilter.SESSION_ATTRIBUTE);
            assertNotNull(injected);
            assertEquals("user-s", injected.getSubject());
            AuthenticatedPrincipal principal = (AuthenticatedPrincipal) protectedAuthed.attributes
                    .get(ServletFilter.PRINCIPAL_ATTRIBUTE);
            assertNotNull(principal);
            assertEquals("session", principal.getAuthType());

            // Protected prefix with valid bearer token also passes.
            Map<String, Object> bearerClaims = new LinkedHashMap<>();
            bearerClaims.put("iss", fixture.config.getIssuer());
            bearerClaims.put("aud", TestSupport.CLIENT_ID);
            bearerClaims.put("sub", "user-b");
            bearerClaims.put("sid", "sid-b");
            bearerClaims.put("iat", fixture.clock.getSeconds());
            bearerClaims.put("exp", fixture.clock.getSeconds() + 3600);
            String bearer = TestSupport.signJwt(TestSupport.jwtHeader("k1", "JWT"), bearerClaims,
                    fixture.keyPair.getPrivate());
            MockedServlet protectedBearer = new MockedServlet();
            protectedBearer.uri = "/admin/settings";
            protectedBearer.requestHeaders.put("Authorization", List.of("Bearer " + bearer));
            filter.doFilter(protectedBearer.request(), protectedBearer.response(),
                    (req, res) -> protectedBearer.chainCalled = true);
            assertTrue(protectedBearer.chainCalled);
            assertNull(protectedBearer.attributes.get(ServletFilter.SESSION_ATTRIBUTE));
            AuthenticatedPrincipal bearerPrincipal = (AuthenticatedPrincipal) protectedBearer.attributes
                    .get(ServletFilter.PRINCIPAL_ATTRIBUTE);
            assertNotNull(bearerPrincipal);
            assertEquals("bearer", bearerPrincipal.getAuthType());

            // Local logout GET route clears cookie and redirects.
            MockedServlet logout = new MockedServlet();
            logout.uri = "/logout";
            logout.requestHeaders.put("Cookie", List.of("brainid_session=servlet-session"));
            filter.doFilter(logout.request(), logout.response(), (req, res) -> logout.chainCalled = true);
            assertEquals(302, logout.status);
            assertFalse(logout.chainCalled);
            assertTrue(logout.responseHeader("Location").startsWith(
                    fixture.authServer.baseUrl() + "/connect/logout?"));
            assertTrue(logout.responseHeader("Set-Cookie")
                    .startsWith("brainid_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax"));
        }
    }


}
