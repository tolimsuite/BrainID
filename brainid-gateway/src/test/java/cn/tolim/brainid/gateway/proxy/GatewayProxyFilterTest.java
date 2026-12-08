package cn.tolim.brainid.gateway.proxy;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.security.adapter.token.JwtTokenVerifier;
import cn.tolim.brainid.gateway.config.GatewayProperties;
import cn.tolim.brainid.gateway.route.GatewayRoutes;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

class GatewayProxyFilterTest {

    private static final String TOKEN = "valid-token";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final JwtTokenVerifier verifier = new JwtTokenVerifier() {
        @Override
        public Optional<String> verify(String token) {
            return TOKEN.equals(token) ? Optional.of("42") : Optional.empty();
        }

        @Override
        public String require(String token) {
            return verify(token).orElseThrow(() -> new UnauthorizedException("INVALID_TOKEN", "invalid token"));
        }
    };

    private final AtomicReference<RecordedRequest> recorded = new AtomicReference<>();
    private HttpServer upstream;
    private UpstreamClient upstreamClient;

    @BeforeEach
    void startUpstream() throws IOException {
        upstream = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        upstream.createContext("/", exchange -> {
            byte[] body = exchange.getRequestBody().readAllBytes();
            Map<String, List<String>> headers = exchange.getRequestHeaders().entrySet().stream()
                    .collect(Collectors.toUnmodifiableMap(
                            Map.Entry::getKey, entry -> List.copyOf(entry.getValue())));
            recorded.set(new RecordedRequest(
                    exchange.getRequestMethod(),
                    exchange.getRequestURI().getPath(),
                    exchange.getRequestURI().getRawQuery(),
                    headers,
                    body));
            byte[] response = "upstream-body".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Set-Cookie", "a=1");
            exchange.getResponseHeaders().add("Set-Cookie", "b=2");
            exchange.getResponseHeaders().add("X-Upstream", "yes");
            exchange.sendResponseHeaders(201, response.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(response);
            }
        });
        upstream.start();
    }

    @AfterEach
    void stopUpstream() {
        if (upstreamClient != null) {
            upstreamClient.close();
        }
        if (upstream != null) {
            upstream.stop(0);
        }
    }

    @Test
    void forwardsTheRequestAndCopiesTheResponse() throws Exception {
        GatewayProxyFilter filter = filter(upstreamUri(), true);
        MockHttpServletRequest request = authenticatedGet("test/resource");
        request.setQueryString("a=1&b=2");
        request.addHeader("Connection", "keep-alive");
        request.addHeader("X-Forwarded-For", "203.0.113.9");
        request.addHeader("X-Forwarded-Port", "9999");
        request.addHeader("Forwarded", "for=203.0.113.9");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (servletRequest, servletResponse) -> { });

        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getContentAsString()).isEqualTo("upstream-body");
        assertThat(response.getHeaders("Set-Cookie")).containsExactly("a=1", "b=2");
        assertThat(response.getHeader("X-Upstream")).isEqualTo("yes");
        RecordedRequest received = recorded.get();
        assertThat(received).isNotNull();
        assertThat(received.method()).isEqualTo("GET");
        assertThat(received.path()).isEqualTo(ApiVersion.path("test/resource"));
        assertThat(received.query()).isEqualTo("a=1&b=2");
        assertThat(header(received, HttpHeaders.AUTHORIZATION)).containsExactly("Bearer " + TOKEN);
        assertThat(header(received, "X-Forwarded-For")).containsExactly("127.0.0.1");
        assertThat(header(received, "X-Forwarded-Proto")).containsExactly("http");
        assertThat(header(received, "X-Forwarded-Port")).isEmpty();
        assertThat(header(received, "Forwarded")).isEmpty();
        assertThat(header(received, "Connection")).isEmpty();
    }

    @Test
    void forwardsTheRequestBody() throws Exception {
        GatewayProxyFilter filter = filter(upstreamUri(), true);
        MockHttpServletRequest request = authenticatedGet("test/resource");
        request.setMethod("POST");
        request.setContentType(MediaType.APPLICATION_JSON_VALUE);
        request.setContent("{\"x\":1}".getBytes(StandardCharsets.UTF_8));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (servletRequest, servletResponse) -> { });

        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(recorded.get().body()).isEqualTo("{\"x\":1}".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void passesNonApiPathsToTheApplication() throws Exception {
        GatewayProxyFilter filter = filter(upstreamUri(), true);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/actuator/health");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean();

        filter.doFilter(request, response, (servletRequest, servletResponse) -> chained.set(true));

        assertThat(chained).isTrue();
        assertThat(recorded.get()).isNull();
    }

    @Test
    void allowsCorsPreflightRequestsWithoutAToken() throws Exception {
        GatewayProxyFilter filter = filter(upstreamUri(), true);
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", ApiVersion.path("test/resource"));
        request.addHeader(HttpHeaders.ORIGIN, "https://portal.example.com");
        request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET");
        request.setRemoteAddr("127.0.0.1");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (servletRequest, servletResponse) -> { });

        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(recorded.get().method()).isEqualTo("OPTIONS");
    }

    @Test
    void encodesAFragmentCharacterInTheQueryInsteadOfTruncatingIt() throws Exception {
        GatewayProxyFilter filter = filter(upstreamUri(), true);
        MockHttpServletRequest request = authenticatedGet("test/resource");
        request.setQueryString("a=1#b=2");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (servletRequest, servletResponse) -> { });

        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(recorded.get().query()).isEqualTo("a=1%23b=2");
    }

    @Test
    void rejectsPathsThatCouldEscapeTheVersionedPrefixAfterNormalization() throws Exception {
        GatewayProxyFilter filter = filter(upstreamUri(), true);
        MockHttpServletRequest request = authenticatedGet("test/%2e%2e/admin");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (servletRequest, servletResponse) -> { });

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentAsString()).contains("INVALID_REQUEST");
        assertThat(recorded.get()).isNull();
    }

    @Test
    void rejectsAProtectedRouteWithoutAValidToken() throws Exception {
        GatewayProxyFilter filter = filter(upstreamUri(), true);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", ApiVersion.path("test/resource"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (servletRequest, servletResponse) -> { });

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
        assertThat(response.getContentAsString()).contains("INVALID_TOKEN");
        assertThat(recorded.get()).isNull();
    }

    @Test
    void routesPublicRequestsWithoutAToken() throws Exception {
        GatewayProxyFilter filter = filter(upstreamUri(), false);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", ApiVersion.path("test/resource"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (servletRequest, servletResponse) -> { });

        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(recorded).isNotNull();
    }

    @Test
    void returnsNotFoundForAnUnmappedApiPath() throws Exception {
        GatewayProxyFilter filter = filter(upstreamUri(), true);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", ApiVersion.path("other"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (servletRequest, servletResponse) -> { });

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(response.getContentAsString()).contains("ROUTE_NOT_FOUND");
    }

    @Test
    void returnsBadGatewayWhenTheUpstreamIsUnreachable() throws Exception {
        GatewayProxyFilter filter = filter(URI.create("http://127.0.0.1:1"), true);
        MockHttpServletRequest request = authenticatedGet("test/resource");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (servletRequest, servletResponse) -> { });

        assertThat(response.getStatus()).isEqualTo(502);
        assertThat(response.getContentAsString()).contains("UPSTREAM_UNAVAILABLE");
    }

    private GatewayProxyFilter filter(URI upstreamUri, boolean authenticationRequired) {
        GatewayProperties properties = new GatewayProperties(
                List.of(new GatewayProperties.Route("test", "test", upstreamUri, authenticationRequired)),
                Duration.ofSeconds(1),
                Duration.ofSeconds(5));
        upstreamClient = new UpstreamClient(properties);
        return new GatewayProxyFilter(new GatewayRoutes(properties), verifier, upstreamClient, JSON);
    }

    private MockHttpServletRequest authenticatedGet(String relativePath) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", ApiVersion.path(relativePath));
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN);
        request.setRemoteAddr("127.0.0.1");
        return request;
    }

    private URI upstreamUri() {
        return URI.create("http://127.0.0.1:" + upstream.getAddress().getPort());
    }

    private static List<String> header(RecordedRequest request, String name) {
        return request.headers().entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(name))
                .flatMap(entry -> entry.getValue().stream())
                .toList();
    }

    private record RecordedRequest(
            String method, String path, String query, Map<String, List<String>> headers, byte[] body) {
    }
}