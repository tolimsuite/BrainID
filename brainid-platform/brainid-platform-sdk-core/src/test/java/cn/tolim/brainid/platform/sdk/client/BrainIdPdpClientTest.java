package cn.tolim.brainid.platform.sdk.client;

import cn.tolim.brainid.platform.sdk.model.AccessMode;
import cn.tolim.brainid.platform.sdk.model.AttributeValue;
import cn.tolim.brainid.platform.sdk.model.AuthorizationCheckRequest;
import cn.tolim.brainid.platform.sdk.model.AuthorizationCheckResponse;
import cn.tolim.brainid.platform.sdk.model.AuthorizationItem;
import cn.tolim.brainid.platform.sdk.model.AuthorizationSnapshotResponse;
import cn.tolim.brainid.platform.sdk.model.AuthorizationVersion;
import cn.tolim.brainid.platform.sdk.model.ColumnMaskStrategy;
import cn.tolim.brainid.platform.sdk.model.DataRequest;
import cn.tolim.brainid.platform.sdk.model.DataScope;
import cn.tolim.brainid.platform.sdk.model.DecisionMode;
import cn.tolim.brainid.platform.sdk.model.FilterOperator;
import cn.tolim.brainid.platform.sdk.model.ResourceAttribute;
import cn.tolim.brainid.platform.sdk.model.SourceType;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BrainIdPdpClientTest {

    private final AtomicInteger responseStatus = new AtomicInteger(200);
    private final AtomicReference<String> responseBody = new AtomicReference<>("{}");
    private final AtomicReference<String> authorizationHeader = new AtomicReference<>();
    private final AtomicReference<String> requestBody = new AtomicReference<>("");
    private final AtomicReference<String> requestMethod = new AtomicReference<>();
    private final AtomicReference<String> requestPath = new AtomicReference<>();
    private final AtomicReference<String> requestQuery = new AtomicReference<>();

    private HttpServer server;
    private BrainIdPdpClient client;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", this::handle);
        server.start();
        client = BrainIdPdpClient.builder(
                "http://localhost:" + server.getAddress().getPort()).build();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void checkParsesDecisionAndDataObligations() {
        responseBody.set("""
                {
                  "allowed": true,
                  "mode": "ALL",
                  "subject": {
                    "userId": "u-1",
                    "username": "zhangsan",
                    "displayName": "Zhang San",
                    "departmentId": "d-1",
                    "instId": "inst-1"
                  },
                  "application": {
                    "appId": "order",
                    "appName": "Order",
                    "accessMode": "RESTRICTED"
                  },
                  "results": [
                    {
                      "code": "api:order:read",
                      "allowed": true,
                      "reasons": [],
                      "sources": [
                        {
                          "type": "ROLE",
                          "id": "r-1",
                          "code": "ORDER_READER",
                          "name": "Order Reader"
                        }
                      ],
                      "data": {
                        "dataset": "order",
                        "scope": "DEPT_TREE",
                        "rowFilter": {
                          "any": [
                            {
                              "all": [
                                {
                                  "field": "department_id",
                                  "op": "IN",
                                  "values": ["d-1", "d-2"]
                                }
                              ]
                            }
                          ]
                        },
                        "columnMasks": [
                          {
                            "column": "phone",
                            "strategy": "PARTIAL",
                            "keepPrefix": 3,
                            "keepSuffix": 4,
                            "mask": "*"
                          }
                        ]
                      }
                    }
                  ],
                  "version": {"tenant": 12, "app": 3},
                  "evaluatedAt": "2026-12-03T20:30:00+08:00"
                }
                """);

        DataRequest data = new DataRequest("order", "read", List.of(
                new ResourceAttribute(
                        "resource.owner_id", AttributeValue.string("u-1")),
                new ResourceAttribute(
                        "resource.department_id", AttributeValue.string("d-2"))));
        AuthorizationCheckRequest request = new AuthorizationCheckRequest(
                DecisionMode.ALL,
                true,
                List.of(new AuthorizationItem("api:order:read", data)));

        AuthorizationCheckResponse response = client.check("token-1", request);

        assertThat(response.allowed()).isTrue();
        assertThat(response.mode()).isEqualTo(DecisionMode.ALL);
        assertThat(response.subject().userId()).isEqualTo("u-1");
        assertThat(response.application().appId()).isEqualTo("order");
        assertThat(response.application().accessMode()).isEqualTo(AccessMode.RESTRICTED);
        assertThat(response.results()).hasSize(1);
        assertThat(response.results().get(0).sources()).singleElement()
                .satisfies(source -> {
                    assertThat(source.type()).isEqualTo(SourceType.ROLE);
                    assertThat(source.code()).isEqualTo("ORDER_READER");
                });
        assertThat(response.results().get(0).data().scope()).isEqualTo(DataScope.DEPT_TREE);
        assertThat(response.results().get(0).data().rowFilter().any()).hasSize(1);
        assertThat(response.results().get(0).data().rowFilter()
                .any().get(0).all()).hasSize(1);
        assertThat(response.results().get(0).data().rowFilter()
                .any().get(0).all().get(0).field()).isEqualTo("department_id");
        assertThat(response.results().get(0).data().rowFilter()
                .any().get(0).all().get(0).op()).isEqualTo(FilterOperator.IN);
        assertThat(response.results().get(0).data().rowFilter()
                .any().get(0).all().get(0).values()).containsExactly("d-1", "d-2");
        assertThat(response.results().get(0).data().columnMasks()).singleElement()
                .satisfies(mask -> {
                    assertThat(mask.column()).isEqualTo("phone");
                    assertThat(mask.strategy()).isEqualTo(ColumnMaskStrategy.PARTIAL);
                    assertThat(mask.keepPrefix()).isEqualTo(3);
                    assertThat(mask.keepSuffix()).isEqualTo(4);
                    assertThat(mask.mask()).isEqualTo("*");
                });
        assertThat(response.version()).isEqualTo(new AuthorizationVersion(12, 3));
        assertThat(response.evaluatedAt())
                .isEqualTo(OffsetDateTime.parse("2026-12-03T20:30:00+08:00"));
        assertThat(authorizationHeader.get()).isEqualTo("Bearer token-1");
        assertThat(requestMethod.get()).isEqualTo("POST");
        assertThat(requestPath.get()).isEqualTo(
                "/apis/brainid.tolim.cn/v1alpha1/api/oauth/v20/authorizations/check");
        assertThat(requestBody.get())
                .contains("\"mode\":\"ALL\"")
                .contains("\"includeProvenance\":true")
                .contains("\"resource.owner_id\"")
                .contains("\"type\":\"STRING\"");
    }

    @Test
    void snapshotParsesPermissionsAndVersion() {
        responseBody.set("""
                {
                  "appId": "order",
                  "appName": "Order",
                  "accessMode": "RESTRICTED",
                  "permissions": ["api:order:read", "dataset:order"],
                  "roles": [
                    {
                      "type": "ROLE",
                      "id": "r-1",
                      "code": "ORDER_READER",
                      "name": "Order Reader"
                    }
                  ],
                  "groups": [],
                  "datasets": [
                    {
                      "dataset": "order",
                      "defaultScope": "NONE",
                      "policyCount": 2
                    }
                  ],
                  "version": {"tenant": 12, "app": 3},
                  "truncated": false
                }
                """);

        AuthorizationSnapshotResponse response = client.snapshot("token-2", 100);

        assertThat(response.appId()).isEqualTo("order");
        assertThat(response.accessMode()).isEqualTo(AccessMode.RESTRICTED);
        assertThat(response.permissions()).containsExactly("api:order:read", "dataset:order");
        assertThat(response.roles()).singleElement()
                .satisfies(role -> assertThat(role.code()).isEqualTo("ORDER_READER"));
        assertThat(response.datasets()).singleElement()
                .satisfies(dataset -> {
                    assertThat(dataset.dataset()).isEqualTo("order");
                    assertThat(dataset.defaultScope().name()).isEqualTo("NONE");
                    assertThat(dataset.policyCount()).isEqualTo(2);
                });
        assertThat(response.version()).isEqualTo(new AuthorizationVersion(12, 3));
        assertThat(response.truncated()).isFalse();
        assertThat(requestMethod.get()).isEqualTo("GET");
        assertThat(requestPath.get()).isEqualTo(
                "/apis/brainid.tolim.cn/v1alpha1/api/oauth/v20/authorizations");
        assertThat(requestQuery.get()).isEqualTo("limit=100");
        assertThat(requestBody.get()).isEmpty();
    }

    @Test
    void httpProblemDetailIsMappedToException() {
        responseStatus.set(401);
        responseBody.set("""
                {
                  "type": "/problems/unauthorized",
                  "title": "Unauthorized",
                  "status": 401,
                  "detail": "Authentication failed",
                  "code": "UNAUTHORIZED",
                  "traceId": "trace-1"
                }
                """);

        assertThatThrownBy(() -> client.check("token-1", request("api:order:read")))
                .isInstanceOfSatisfying(BrainIdPdpException.class, exception -> {
                    assertThat(exception.statusCode()).isEqualTo(401);
                    assertThat(exception.code()).isEqualTo("UNAUTHORIZED");
                    assertThat(exception.isUnauthorized()).isTrue();
                    assertThat(exception.problem().traceId()).isEqualTo("trace-1");
                    assertThat(exception.getCause()).isNull();
                });
    }

    @Test
    void nonJsonErrorBodyKeepsHttpStatus() {
        responseStatus.set(500);
        responseBody.set("upstream unavailable");

        assertThatThrownBy(() -> client.check("token-1", request("api:order:read")))
                .isInstanceOfSatisfying(BrainIdPdpException.class, exception -> {
                    assertThat(exception.statusCode()).isEqualTo(500);
                    assertThat(exception.code()).isEqualTo("HTTP_500");
                    assertThat(exception.isServerError()).isTrue();
                    assertThat(exception.getCause()).isNotNull();
                });
    }

    @Test
    void invalidSuccessBodyBecomesProtocolFailure() {
        responseBody.set("not-json");

        assertThatThrownBy(() -> client.check("token-1", request("api:order:read")))
                .isInstanceOfSatisfying(BrainIdPdpException.class, exception -> {
                    assertThat(exception.statusCode()).isZero();
                    assertThat(exception.code()).isEqualTo("PROTOCOL_ERROR");
                    assertThat(exception.isProtocolFailure()).isTrue();
                    assertThat(exception.isTransportFailure()).isFalse();
                    assertThat(exception.getCause()).isNotNull();
                });
    }

    @Test
    void unknownEnumBecomesProtocolFailure() {
        responseBody.set("""
                {
                  "appId": "order",
                  "appName": "Order",
                  "accessMode": "UNKNOWN",
                  "permissions": [],
                  "roles": [],
                  "groups": [],
                  "datasets": [],
                  "version": {"tenant": 1, "app": 1},
                  "truncated": false
                }
                """);

        assertThatThrownBy(() -> client.snapshot("token-1"))
                .isInstanceOfSatisfying(BrainIdPdpException.class, exception -> {
                    assertThat(exception.code()).isEqualTo("PROTOCOL_ERROR");
                    assertThat(exception.getCause()).isNotNull();
                });
    }

    @Test
    void missingDecisionResultsBecomeProtocolFailure() {
        responseBody.set("""
                {
                  "allowed": true,
                  "mode": "ALL",
                  "subject": {
                    "userId": "u-1",
                    "username": "zhangsan",
                    "instId": "inst-1"
                  },
                  "application": {
                    "appId": "order",
                    "appName": "Order",
                    "accessMode": "RESTRICTED"
                  },
                  "version": {"tenant": 1, "app": 1},
                  "evaluatedAt": "2026-12-03T20:30:00+08:00"
                }
                """);

        assertThatThrownBy(() -> client.check("token-1", request("api:order:read")))
                .isInstanceOfSatisfying(BrainIdPdpException.class, exception -> {
                    assertThat(exception.code()).isEqualTo("PROTOCOL_ERROR");
                    assertThat(exception.getCause()).isNotNull();
                });
    }

    @Test
    void invalidRequestsFailBeforeNetworkCall() {
        assertThatThrownBy(() -> new AuthorizationCheckRequest(
                DecisionMode.ALL, false, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("requests");

        assertThatThrownBy(() -> new AuthorizationCheckRequest(
                DecisionMode.ALL,
                false,
                List.of(
                        AuthorizationItem.of("api:order:read"),
                        AuthorizationItem.of("api:order:read"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("duplicate");

        assertThatThrownBy(() -> client.check(
                "token with space", request("api:order:read")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("whitespace");

        assertThatThrownBy(() -> client.snapshot("token-1", 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("limit");

        assertThatThrownBy(() -> new ResourceAttribute(
                "owner_id", AttributeValue.string("u-1")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("resource.");
    }

    private static AuthorizationCheckRequest request(String code) {
        return new AuthorizationCheckRequest(
                DecisionMode.ALL, false, List.of(AuthorizationItem.of(code)));
    }

    private void handle(HttpExchange exchange) throws IOException {
        requestMethod.set(exchange.getRequestMethod());
        requestPath.set(exchange.getRequestURI().getPath());
        requestQuery.set(exchange.getRequestURI().getQuery());
        authorizationHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
        requestBody.set(new String(
                exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));

        byte[] body = responseBody.get().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(responseStatus.get(), body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }
}
