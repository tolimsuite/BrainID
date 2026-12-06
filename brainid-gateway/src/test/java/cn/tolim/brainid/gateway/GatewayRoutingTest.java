package cn.tolim.brainid.gateway;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayRoutingTest {

    private static final String API_PREFIX = "/apis/brainid.tolim.cn/v1alpha1";
    private static final TestUpstream OAUTH_UPSTREAM = TestUpstream.start("oauth");
    private static final TestUpstream MGPT_UPSTREAM = TestUpstream.start("mgpt");
    private static final TestUpstream OPENAPI_UPSTREAM = TestUpstream.start("openapi");

    @LocalServerPort
    private int port;

    @Autowired
    private GatewayApplication application;

    private WebTestClient client;

    @DynamicPropertySource
    static void registerUpstreams(DynamicPropertyRegistry registry) {
        registry.add("brainid.gateway.routes.oauth-uri", OAUTH_UPSTREAM::uri);
        registry.add("brainid.gateway.routes.mgpt-uri", MGPT_UPSTREAM::uri);
        registry.add("brainid.gateway.routes.openapi-uri", OPENAPI_UPSTREAM::uri);
    }

    @BeforeEach
    void setUp() {
        client = WebTestClient.bindToServer()
                .baseUrl("http://127.0.0.1:" + port)
                .build();
    }

    @AfterAll
    static void stopUpstreams() {
        OAUTH_UPSTREAM.close();
        MGPT_UPSTREAM.close();
        OPENAPI_UPSTREAM.close();
    }

    @Test
    void contextUsesReactiveStack() {
        assertThat(application).isNotNull();
        assertThat(Inventory.hasServletStack()).isFalse();
    }

    @Test
    void oauthRouteForwardsPathAndHeadersWithoutStripping() {
        client.get()
                .uri(API_PREFIX + "/sign/login?continue=/main")
                .header("X-Test-Header", "oauth-value")
                .header("X-Correlation-Id", "oauth-request-1")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-Correlation-Id", "oauth-request-1")
                .expectBody(String.class)
                .isEqualTo("oauth|" + API_PREFIX + "/sign/login|oauth-value|oauth-request-1");

        assertThat(OAUTH_UPSTREAM.lastQuery()).isEqualTo("continue=/main");
    }

    @Test
    void mgptRouteForwardsTheFullApiPathAndHeaders() {
        client.post()
                .uri("/apis/brainid.tolim.cn/v1alpha1/apps")
                .header("X-Test-Header", "mgpt-value")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().exists("X-Correlation-Id")
                .expectBody(String.class)
                .consumeWith(result -> {
                    String body = result.getResponseBody();
                    assertThat(body).startsWith("mgpt|/apis/brainid.tolim.cn/v1alpha1/apps|mgpt-value|");
                });
    }

    @Test
    void oauthProtocolPathsTakePrecedenceOverTheManagementRoute() {
        client.get()
                .uri("/apis/brainid.tolim.cn/v1alpha1/authz/oauth/v20/authorize")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> assertThat(result.getResponseBody())
                        .startsWith("oauth|/apis/brainid.tolim.cn/v1alpha1/authz/oauth/v20/authorize|"));
    }

    @Test
    void oauthUserInfoAndPdpPathsTakePrecedenceOverTheManagementRoute() {
        client.get()
                .uri(API_PREFIX + "/connect/v10/userinfo")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> assertThat(result.getResponseBody())
                        .startsWith("oauth|" + API_PREFIX + "/connect/v10/userinfo|"));

        client.post()
                .uri(API_PREFIX + "/oauth/v20/authorizations/check")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> assertThat(result.getResponseBody())
                        .startsWith("oauth|" + API_PREFIX + "/oauth/v20/authorizations/check|"));
    }

    @Test
    void directoryAndRadiusStatusPathsTakePrecedenceOverTheManagementRoute() {
        client.get()
                .uri(API_PREFIX + "/directory/status")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> assertThat(result.getResponseBody())
                        .startsWith("oauth|" + API_PREFIX + "/directory/status|"));

        client.get()
                .uri(API_PREFIX + "/radius/status")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> assertThat(result.getResponseBody())
                        .startsWith("oauth|" + API_PREFIX + "/radius/status|"));
    }

    @Test
    void openApiPathsRouteToTheOpenApiService() {
        client.get()
                .uri(API_PREFIX + "/open/idm/Users")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> assertThat(result.getResponseBody())
                        .startsWith("openapi|" + API_PREFIX + "/open/idm/Users|"));

        client.get()
                .uri(API_PREFIX + "/open/idm/SCIM/v2/Users")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> assertThat(result.getResponseBody())
                        .startsWith("openapi|" + API_PREFIX + "/open/idm/SCIM/v2/Users|"));
    }

    @Test
    void casLoginUsesTheCanonicalPrefixedEndpoint() {
        client.get()
                .uri(API_PREFIX + "/authz/cas/login?service=https%3A%2F%2Fapp.example.test")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .consumeWith(result -> assertThat(result.getResponseBody())
                        .startsWith("oauth|" + API_PREFIX + "/authz/cas/login|"));
    }

    @Test
    void unmatchedRouteReturnsProblemJson() {
        client.get()
                .uri("/not-routed")
                .header("X-Correlation-Id", "missing-route-1")
                .exchange()
                .expectStatus().isNotFound()
                .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .expectHeader().valueEquals("X-Correlation-Id", "missing-route-1")
                .expectBody()
                .jsonPath("$.type").isEqualTo("/problems/route_not_found")
                .jsonPath("$.status").isEqualTo(404)
                .jsonPath("$.code").isEqualTo("ROUTE_NOT_FOUND")
                .jsonPath("$.traceId").isEqualTo("missing-route-1")
                .jsonPath("$.detail").isEqualTo("No gateway route matched the request path")
                .jsonPath("$.exception").doesNotExist();
    }

    @Test
    void upstreamServerErrorIsReplacedWithProblemJson() {
        client.get()
                .uri("/apis/brainid.tolim.cn/v1alpha1/boom")
                .header("X-Correlation-Id", "upstream-error-1")
                .exchange()
                .expectStatus().isEqualTo(500)
                .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .expectHeader().valueEquals("X-Correlation-Id", "upstream-error-1")
                .expectBody()
                .jsonPath("$.status").isEqualTo(500)
                .jsonPath("$.code").isEqualTo("UPSTREAM_ERROR")
                .jsonPath("$.traceId").isEqualTo("upstream-error-1")
                .jsonPath("$.detail").doesNotExist();
    }

    @Test
    void corsPreflightIsHandledByTheGateway() {
        client.options()
                .uri(API_PREFIX + "/sign/login")
                .header("Origin", "http://localhost:4200")
                .header("Access-Control-Request-Method", "GET")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("Access-Control-Allow-Origin",
                        "http://localhost:4200")
                .expectHeader().valueEquals("Access-Control-Allow-Credentials", "true");
    }

    @Test
    void corsPreflightRejectsUnlistedOrigin() {
        client.options()
                .uri(API_PREFIX + "/sign/login")
                .header("Origin", "https://attacker.example")
                .header("Access-Control-Request-Method", "GET")
                .exchange()
                .expectStatus().isForbidden()
                .expectHeader().doesNotExist("Access-Control-Allow-Origin");
    }

    @Test
    void healthEndpointIsUp() {
        client.get()
                .uri("/actuator/health")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("UP");
    }

    private static final class TestUpstream {

        private final HttpServer server;
        private volatile String lastQuery = "";

        private TestUpstream(HttpServer server) {
            this.server = server;
        }

        static TestUpstream start(String service) {
            try {
                HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
                TestUpstream upstream = new TestUpstream(server);
                server.createContext("/", upstream.handler(service));
                server.start();
                return upstream;
            } catch (IOException exception) {
                throw new UncheckedIOException("Failed to start test upstream " + service, exception);
            }
        }

        String uri() {
            return "http://127.0.0.1:" + server.getAddress().getPort();
        }

        String lastQuery() {
            return lastQuery;
        }

        void close() {
            server.stop(0);
        }

        private HttpHandler handler(String service) {
            return exchange -> {
                lastQuery = exchange.getRequestURI().getRawQuery();
                String path = exchange.getRequestURI().getRawPath();
                if (path.endsWith("/boom")) {
                    respond(exchange, 500,
                            "stacktrace and upstream secret must not leak");
                    return;
                }
                String testHeader = exchange.getRequestHeaders()
                        .getFirst("X-Test-Header");
                String correlationId = exchange.getRequestHeaders()
                        .getFirst("X-Correlation-Id");
                respond(exchange, 200,
                        service + "|" + path + "|" + testHeader + "|" + correlationId);
            };
        }

        private void respond(HttpExchange exchange, int status, String body)
                throws IOException {
            byte[] payload = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
            exchange.sendResponseHeaders(status, payload.length);
            exchange.getResponseBody().write(payload);
            exchange.close();
        }
    }

    private static final class Inventory {

        private Inventory() {
        }

        static boolean hasServletStack() {
            ClassLoader classLoader = Inventory.class.getClassLoader();
            try {
                Class.forName("org.springframework.web.servlet.DispatcherServlet", false, classLoader);
                return true;
            } catch (ClassNotFoundException exception) {
                return false;
            }
        }
    }
}
