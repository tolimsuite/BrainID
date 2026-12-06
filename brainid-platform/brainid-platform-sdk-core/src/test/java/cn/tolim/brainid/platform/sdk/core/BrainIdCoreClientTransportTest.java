package cn.tolim.brainid.platform.sdk.core;

import cn.tolim.brainid.platform.sdk.core.model.CreateUserRequest;
import cn.tolim.brainid.platform.sdk.core.model.EnforceRequest;
import cn.tolim.brainid.platform.sdk.core.model.EnforceResult;
import cn.tolim.brainid.platform.sdk.core.model.GroupMember;
import cn.tolim.brainid.platform.sdk.core.model.Page;
import cn.tolim.brainid.platform.sdk.core.model.Role;
import cn.tolim.brainid.platform.sdk.core.model.User;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.Authenticator;
import java.net.CookieHandler;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BrainIdCoreClientTransportTest {

    private final AtomicReference<String> method = new AtomicReference<>();
    private final AtomicReference<String> rawPath = new AtomicReference<>();
    private final AtomicReference<String> rawQuery = new AtomicReference<>();
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private final AtomicReference<String> contentType = new AtomicReference<>();
    private final AtomicReference<String> requestBody = new AtomicReference<>("");
    private final AtomicInteger responseStatus = new AtomicInteger(200);
    private final AtomicReference<String> responseBody = new AtomicReference<>("{}");
    private final AtomicReference<String> responseContentType =
            new AtomicReference<>("application/json");

    private HttpServer server;
    private BrainIdCoreClient client;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        server.createContext("/", this::handle);
        server.start();
        client = BrainIdCoreClient.builder()
                .baseUri("http://127.0.0.1:" + server.getAddress().getPort())
                .appId("order")
                .appSecret("app-secret")
                .build();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void listUsersSendsBasicAuthAndParsesPage() {
        responseBody.set("""
                {
                  "page": 2,
                  "size": 2,
                  "totalPages": 3,
                  "totalElements": 5,
                  "items": [
                    {
                      "id": "user-1",
                      "username": "alice",
                      "displayName": "Alice",
                      "email": "alice@example.com",
                      "mobile": "13800000000",
                      "orgId": "org-1",
                      "active": true,
                      "status": 1,
                      "createdDate": "2026-01-02 03:04:05",
                      "unexpected": "ignored"
                    }
                  ],
                  "unexpectedPageField": true
                }
                """);

        Page<User> page = client.listUsers(2, 2);

        assertThat(page.page()).isEqualTo(2);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalPages()).isEqualTo(3);
        assertThat(page.totalElements()).isEqualTo(5);
        assertThat(page.items()).singleElement().satisfies(user -> {
            assertThat(user.id()).isEqualTo("user-1");
            assertThat(user.username()).isEqualTo("alice");
            assertThat(user.email()).isEqualTo("alice@example.com");
            assertThat(user.orgId()).isEqualTo("org-1");
            assertThat(user.active()).isTrue();
            assertThat(user.status()).isEqualTo(1);
            assertThat(user.createdAt()).isEqualTo("2026-01-02 03:04:05");
        });
        assertThat(method.get()).isEqualTo("GET");
        assertThat(rawPath.get())
                .isEqualTo("/apis/brainid.tolim.cn/v1alpha1/open/idm/Users");
        assertThat(rawQuery.get()).isEqualTo("page=2&size=2");
        assertThat(decodeBasic(authorization.get())).isEqualTo("order:app-secret");
    }

    @Test
    void listUsersEncodesFilterParameters() {
        responseBody.set("""
                {"page": 1, "size": 5, "totalPages": 0, "totalElements": 0, "items": []}
                """);
        Map<String, String> filter = new LinkedHashMap<>();
        filter.put("userName", "Zhang San/李");
        filter.put("email", "alice+tag@example.com");

        Page<User> page = client.listUsers(1, 5, filter);

        assertThat(page.items()).isEmpty();
        assertThat(rawQuery.get())
                .isEqualTo("page=1&size=5&userName=Zhang+San%2F%E6%9D%8E"
                        + "&email=alice%2Btag%40example.com");
    }

    @Test
    void getUserEncodesIdentifierInPath() {
        responseBody.set("""
                {"id": "user 1/2?x#y", "username": "alice"}
                """);

        User user = client.getUser("user 1/2?x#y");

        assertThat(user.id()).isEqualTo("user 1/2?x#y");
        assertThat(method.get()).isEqualTo("GET");
        assertThat(rawPath.get())
                .isEqualTo("/apis/brainid.tolim.cn/v1alpha1/open/idm/Users/user%201%2F2%3Fx%23y");
        assertThat(rawQuery.get()).isNull();
    }

    @Test
    void problemDetailErrorIsMapped() {
        responseStatus.set(404);
        responseContentType.set("application/problem+json");
        responseBody.set("""
                {
                  "type": "/problems/not_found",
                  "title": "Not Found",
                  "status": 404,
                  "detail": "User was not found: missing",
                  "code": "USER_NOT_FOUND",
                  "traceId": "trace-1"
                }
                """);

        assertThatThrownBy(() -> client.getUser("missing"))
                .isInstanceOfSatisfying(BrainIdCoreException.class, exception -> {
                    assertThat(exception.statusCode()).isEqualTo(404);
                    assertThat(exception.errorCode()).isEqualTo("USER_NOT_FOUND");
                    assertThat(exception.detail()).isEqualTo("User was not found: missing");
                    assertThat(exception.getMessage())
                            .contains("404", "USER_NOT_FOUND", "User was not found: missing")
                            .doesNotContain("app-secret");
                });
    }

    @Test
    void nullJsonBodyOnSuccessIsProtocolFailure() {
        responseBody.set("null");

        assertThatThrownBy(() -> client.getUser("user-1"))
                .isInstanceOfSatisfying(BrainIdCoreException.class, exception -> {
                    assertThat(exception.statusCode()).isZero();
                    assertThat(exception.getMessage()).contains("JSON null");
                });
    }

    @Test
    void nullJsonBodyOnErrorKeepsHttpStatus() {
        responseStatus.set(502);
        responseBody.set("null");

        assertThatThrownBy(() -> client.getUser("user-1"))
                .isInstanceOfSatisfying(BrainIdCoreException.class, exception -> {
                    assertThat(exception.statusCode()).isEqualTo(502);
                    assertThat(exception.errorCode()).isNull();
                    assertThat(exception.detail()).isNull();
                    assertThat(exception.getMessage()).contains("502");
                });
    }

    @Test
    void nonProblemErrorBodyIsNotExposed() {
        responseStatus.set(500);
        responseContentType.set("text/plain");
        responseBody.set("upstream exploded at host-internal-01");

        assertThatThrownBy(() -> client.listUsers(1, 1))
                .isInstanceOfSatisfying(BrainIdCoreException.class, exception -> {
                    assertThat(exception.statusCode()).isEqualTo(500);
                    assertThat(exception.errorCode()).isNull();
                    assertThat(exception.detail()).isNull();
                    assertThat(exception.getMessage())
                            .contains("500")
                            .doesNotContain("host-internal-01");
                });
    }

    @Test
    void deleteUserAcceptsNoContentResponse() {
        responseStatus.set(204);
        responseBody.set(null);

        client.deleteUser("user-1");

        assertThat(method.get()).isEqualTo("DELETE");
        assertThat(rawPath.get())
                .isEqualTo("/apis/brainid.tolim.cn/v1alpha1/open/idm/Users/user-1");
        assertThat(decodeBasic(authorization.get())).isEqualTo("order:app-secret");
    }

    @Test
    void createUserSendsJsonBodyWithoutNullFields() {
        responseStatus.set(201);
        responseBody.set("""
                {"id": "user-1", "username": "alice", "orgId": "org-1", "active": true}
                """);

        User user = client.createUser(
                new CreateUserRequest("alice", null, "Alice", null, null, "org-1", true));

        assertThat(user.id()).isEqualTo("user-1");
        assertThat(user.orgId()).isEqualTo("org-1");
        assertThat(method.get()).isEqualTo("POST");
        assertThat(rawPath.get())
                .isEqualTo("/apis/brainid.tolim.cn/v1alpha1/open/idm/Users");
        assertThat(contentType.get()).startsWith("application/json");
        assertThat(requestBody.get())
                .contains("\"username\":\"alice\"")
                .contains("\"displayName\":\"Alice\"")
                .contains("\"orgId\":\"org-1\"")
                .contains("\"active\":true")
                .doesNotContain("\"password\"")
                .doesNotContain("\"email\"")
                .doesNotContain("\"mobile\"");
    }

    @Test
    void addGroupMembersPostsMemberIdsAndParsesMemberPage() {
        responseBody.set("""
                {
                  "page": 1,
                  "size": 100,
                  "totalPages": 1,
                  "totalElements": 1,
                  "items": [
                    {
                      "id": "member-1",
                      "memberId": "user-1",
                      "username": "alice",
                      "displayName": "Alice",
                      "type": "USER",
                      "createdDate": "2026-01-02 03:04:05"
                    }
                  ]
                }
                """);

        Page<GroupMember> members =
                client.addGroupMembers("group 1", List.of("user-1", "user 2"));

        assertThat(members.items()).singleElement().satisfies(member -> {
            assertThat(member.id()).isEqualTo("member-1");
            assertThat(member.memberId()).isEqualTo("user-1");
            assertThat(member.type()).isEqualTo("USER");
            assertThat(member.createdAt()).isEqualTo("2026-01-02 03:04:05");
        });
        assertThat(method.get()).isEqualTo("POST");
        assertThat(rawPath.get())
                .isEqualTo("/apis/brainid.tolim.cn/v1alpha1/open/idm/Groups/group%201/members");
        assertThat(requestBody.get()).contains("\"memberIds\":[\"user-1\",\"user 2\"]");
    }

    @Test
    void removeGroupMembersSendsRepeatedEncodedMemberIds() {
        responseStatus.set(204);
        responseBody.set(null);

        client.removeGroupMembers("group-1", List.of("user 1", "user-2"));

        assertThat(method.get()).isEqualTo("DELETE");
        assertThat(rawPath.get())
                .isEqualTo("/apis/brainid.tolim.cn/v1alpha1/open/idm/Groups/group-1/members");
        assertThat(rawQuery.get()).isEqualTo("memberIds=user+1&memberIds=user-2");
        assertThat(decodeBasic(authorization.get())).isEqualTo("order:app-secret");
    }

    @Test
    void listRolesSendsAppIdAndPagination() {
        responseBody.set("""
                {
                  "page": 1,
                  "size": 10,
                  "totalPages": 1,
                  "totalElements": 1,
                  "items": [
                    {
                      "id": "role-1",
                      "code": "admin",
                      "name": "Administrator",
                      "category": "APP",
                      "appId": "portal",
                      "active": true,
                      "status": 1,
                      "description": "",
                      "createdDate": "2026-01-02 03:04:05"
                    }
                  ]
                }
                """);

        Page<Role> page = client.listRoles("portal", 1, 10);

        assertThat(page.items()).singleElement().satisfies(role -> {
            assertThat(role.code()).isEqualTo("admin");
            assertThat(role.name()).isEqualTo("Administrator");
            assertThat(role.category()).isEqualTo("APP");
            assertThat(role.appId()).isEqualTo("portal");
            assertThat(role.active()).isTrue();
        });
        assertThat(rawPath.get())
                .isEqualTo("/apis/brainid.tolim.cn/v1alpha1/open/idm/Roles");
        assertThat(rawQuery.get()).isEqualTo("appId=portal&page=1&size=10");
    }

    @Test
    void listRolesOmitsBlankAppIdFilter() {
        responseBody.set("""
                {"page": 2, "size": 5, "totalPages": 0, "totalElements": 0, "items": []}
                """);

        client.listRoles(" ", 2, 5);

        assertThat(rawQuery.get()).isEqualTo("page=2&size=5");
    }

    @Test
    void listPoliciesSendsPtypeOnlyWhenPresent() {
        responseBody.set("""
                {"page": 1, "size": 10, "totalPages": 1, "totalElements": 1,
                 "items": [{"id": "p-1", "ptype": "p", "v0": "user-1", "v1": "default",
                            "v2": "doc-1", "v3": "read", "v4": "allow"}]}
                """);

        client.listPolicies(1, 10, "p");

        assertThat(rawPath.get())
                .isEqualTo("/apis/brainid.tolim.cn/v1alpha1/open/idm/Policies");
        assertThat(rawQuery.get()).isEqualTo("page=1&size=10&ptype=p");

        client.listPolicies(1, 10, null);

        assertThat(rawQuery.get()).isEqualTo("page=1&size=10");
    }

    @Test
    void listPoliciesEnforcesAllowedFromResponse() {
        responseBody.set("""
                {"allowed": true, "reason": "ignored"}
                """);

        EnforceResult result = client.enforcePolicy(
                new EnforceRequest("user-1", "default", "doc-1", "read",
                        Map.of("ip", "10.0.0.1")));

        assertThat(result.allowed()).isTrue();
        assertThat(method.get()).isEqualTo("POST");
        assertThat(rawPath.get())
                .isEqualTo("/apis/brainid.tolim.cn/v1alpha1/open/idm/Policies/enforce");
        assertThat(requestBody.get())
                .contains("\"sub\":\"user-1\"")
                .contains("\"dom\":\"default\"")
                .contains("\"obj\":\"doc-1\"")
                .contains("\"act\":\"read\"")
                .contains("\"context\":{\"ip\":\"10.0.0.1\"}");
    }

    @Test
    void enforcePolicyRejectsResponseWithoutAllowedField() {
        responseBody.set("{}");

        assertThatThrownBy(() -> client.enforcePolicy(
                new EnforceRequest("user-1", "default", "doc-1", "read", null)))
                .isInstanceOfSatisfying(BrainIdCoreException.class, exception -> {
                    assertThat(exception.statusCode()).isZero();
                    assertThat(exception.getMessage()).contains("allowed");
                    assertThat(exception.getMessage()).doesNotContain("app-secret");
                });
    }

    @Test
    void transportFailureUsesStatusZeroAndSanitizedMessage() {
        URI baseUri = URI.create("http://127.0.0.1:1");
        BrainIdCoreClient failingClient = new BrainIdCoreClient(
                new FailingHttpClient(), baseUri, "order", "app-secret",
                Duration.ofSeconds(2));

        assertThatThrownBy(() -> failingClient.listUsers(1, 1))
                .isInstanceOfSatisfying(BrainIdCoreException.class, exception -> {
                    assertThat(exception.statusCode()).isZero();
                    assertThat(exception.errorCode()).isNull();
                    assertThat(exception.getMessage())
                            .contains("failed before a response was received")
                            .doesNotContain("app-secret");
                });
    }

    private void handle(HttpExchange exchange) throws IOException {
        method.set(exchange.getRequestMethod());
        rawPath.set(exchange.getRequestURI().getRawPath());
        rawQuery.set(exchange.getRequestURI().getRawQuery());
        authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
        contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
        requestBody.set(new String(
                exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        respond(exchange, responseStatus.get(), responseBody.get(), responseContentType.get());
    }

    private static void respond(
            HttpExchange exchange, int status, String body, String contentType)
            throws IOException {
        if (contentType != null) {
            exchange.getResponseHeaders().add("Content-Type", contentType);
        }
        if (body == null || body.isEmpty()) {
            exchange.sendResponseHeaders(status, -1);
        } else {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
        exchange.close();
    }

    private static String decodeBasic(String header) {
        assertThat(header).startsWith("Basic ");
        return new String(
                Base64.getDecoder().decode(header.substring(6)), StandardCharsets.UTF_8);
    }

    private static final class FailingHttpClient extends HttpClient {

        @Override
        public Optional<CookieHandler> cookieHandler() {
            return Optional.empty();
        }

        @Override
        public Optional<Duration> connectTimeout() {
            return Optional.empty();
        }

        @Override
        public Redirect followRedirects() {
            return Redirect.NEVER;
        }

        @Override
        public Optional<ProxySelector> proxy() {
            return Optional.empty();
        }

        @Override
        public SSLContext sslContext() {
            return null;
        }

        @Override
        public SSLParameters sslParameters() {
            return new SSLParameters();
        }

        @Override
        public Optional<Authenticator> authenticator() {
            return Optional.empty();
        }

        @Override
        public Version version() {
            return Version.HTTP_1_1;
        }

        @Override
        public Optional<Executor> executor() {
            return Optional.empty();
        }

        @Override
        public <T> HttpResponse<T> send(
                HttpRequest request, HttpResponse.BodyHandler<T> responseBodyHandler)
                throws IOException {
            throw new IOException("connection refused");
        }

        @Override
        public <T> CompletableFuture<HttpResponse<T>> sendAsync(
                HttpRequest request, HttpResponse.BodyHandler<T> responseBodyHandler) {
            throw new UnsupportedOperationException("sendAsync is not used");
        }

        @Override
        public <T> CompletableFuture<HttpResponse<T>> sendAsync(
                HttpRequest request,
                HttpResponse.BodyHandler<T> responseBodyHandler,
                HttpResponse.PushPromiseHandler<T> pushPromiseHandler) {
            throw new UnsupportedOperationException("sendAsync is not used");
        }
    }
}