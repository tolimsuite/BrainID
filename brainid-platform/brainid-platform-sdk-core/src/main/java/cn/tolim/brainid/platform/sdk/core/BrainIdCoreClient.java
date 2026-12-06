package cn.tolim.brainid.platform.sdk.core;

import cn.tolim.brainid.platform.sdk.core.model.CreateOrganizationRequest;
import cn.tolim.brainid.platform.sdk.core.model.CreateUserRequest;
import cn.tolim.brainid.platform.sdk.core.model.EnforceRequest;
import cn.tolim.brainid.platform.sdk.core.model.EnforceResult;
import cn.tolim.brainid.platform.sdk.core.model.Group;
import cn.tolim.brainid.platform.sdk.core.model.GroupMember;
import cn.tolim.brainid.platform.sdk.core.model.Organization;
import cn.tolim.brainid.platform.sdk.core.model.Page;
import cn.tolim.brainid.platform.sdk.core.model.Policy;
import cn.tolim.brainid.platform.sdk.core.model.Role;
import cn.tolim.brainid.platform.sdk.core.model.UpdateOrganizationRequest;
import cn.tolim.brainid.platform.sdk.core.model.UpdateUserRequest;
import cn.tolim.brainid.platform.sdk.core.model.User;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

public final class BrainIdCoreClient {

    // The SDK must stay independent of server modules, so it cannot reuse ApiVersion.PREFIX.
    public static final String API_BASE_PATH = "/apis/brainid.tolim.cn/v1alpha1/open/idm";

    private static final String USER_AGENT = "brainid-platform-sdk-core/0.1.0";

    private final HttpClient httpClient;
    private final URI baseUri;
    private final String appId;
    private final String appSecret;
    private final Duration requestTimeout;
    private final ObjectMapper objectMapper;

    public BrainIdCoreClient(
            HttpClient httpClient,
            URI baseUri,
            String appId,
            String appSecret,
            Duration requestTimeout) {
        this.httpClient = httpClient;
        this.baseUri = normalizeBaseUri(baseUri);
        this.appId = requireAppId(appId);
        this.appSecret = requireText(appSecret, "appSecret");
        if (requestTimeout == null || requestTimeout.isZero() || requestTimeout.isNegative()) {
            throw new IllegalArgumentException("requestTimeout must be positive");
        }
        this.requestTimeout = requestTimeout;
        // Update requests omit null fields so a partial update does not clear server values.
        this.objectMapper = JsonMapper.builder()
                .defaultPropertyInclusion(JsonInclude.Value.construct(
                        JsonInclude.Include.NON_NULL, JsonInclude.Include.ALWAYS))
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build();
    }

    public static Builder builder() {
        return new Builder();
    }

    public URI baseUri() {
        return baseUri;
    }

    public Page<User> listUsers(int page, int size) {
        return listUsers(page, size, Map.of());
    }

    public Page<User> listUsers(int page, int size, Map<String, String> filter) {
        requirePage(page, size);
        if (filter == null) {
            throw new IllegalArgumentException(
                    "filter is required; omit it with the listUsers(page, size) overload");
        }
        Map<String, String> parameters = pageParameters(page, size);
        for (Map.Entry<String, String> entry : filter.entrySet()) {
            String name = requireText(entry.getKey(), "filter name");
            if ("page".equals(name) || "size".equals(name)) {
                throw new IllegalArgumentException(
                        "filter must not override the reserved parameter: " + name);
            }
            parameters.put(name, requireText(entry.getValue(), "filter value for " + name));
        }
        return getPage("/Users" + query(parameters), User.class, "list users");
    }

    public User createUser(CreateUserRequest request) {
        HttpRequest httpRequest = jsonRequest("/Users", "POST", request, "create user").build();
        return exchange(httpRequest, objectMapper.getTypeFactory().constructType(User.class),
                "create user");
    }

    public User getUser(String id) {
        HttpRequest httpRequest = get("/Users/" + encodePath(id, "id"));
        return exchange(httpRequest, objectMapper.getTypeFactory().constructType(User.class),
                "get user");
    }

    public User updateUser(String id, UpdateUserRequest request) {
        HttpRequest httpRequest = jsonRequest(
                "/Users/" + encodePath(id, "id"), "PUT", request, "update user").build();
        return exchange(httpRequest, objectMapper.getTypeFactory().constructType(User.class),
                "update user");
    }

    public void deleteUser(String id) {
        requireSuccess(execute(delete("/Users/" + encodePath(id, "id")), "delete user"),
                "delete user");
    }

    public Page<Organization> listOrganizations(int page, int size) {
        requirePage(page, size);
        return getPage("/Organizations" + query(pageParameters(page, size)),
                Organization.class, "list organizations");
    }

    public Organization createOrganization(CreateOrganizationRequest request) {
        HttpRequest httpRequest = jsonRequest(
                "/Organizations", "POST", request, "create organization").build();
        return exchange(httpRequest,
                objectMapper.getTypeFactory().constructType(Organization.class),
                "create organization");
    }

    public Organization getOrganization(String id) {
        HttpRequest httpRequest = get("/Organizations/" + encodePath(id, "id"));
        return exchange(httpRequest,
                objectMapper.getTypeFactory().constructType(Organization.class),
                "get organization");
    }

    public Organization updateOrganization(String id, UpdateOrganizationRequest request) {
        HttpRequest httpRequest = jsonRequest(
                "/Organizations/" + encodePath(id, "id"), "PUT", request,
                "update organization").build();
        return exchange(httpRequest,
                objectMapper.getTypeFactory().constructType(Organization.class),
                "update organization");
    }

    public void deleteOrganization(String id) {
        requireSuccess(execute(
                delete("/Organizations/" + encodePath(id, "id")), "delete organization"),
                "delete organization");
    }

    public Page<Group> listGroups(int page, int size) {
        requirePage(page, size);
        return getPage("/Groups" + query(pageParameters(page, size)),
                Group.class, "list groups");
    }

    public Group getGroup(String id) {
        HttpRequest httpRequest = get("/Groups/" + encodePath(id, "id"));
        return exchange(httpRequest, objectMapper.getTypeFactory().constructType(Group.class),
                "get group");
    }

    public Page<GroupMember> addGroupMembers(String groupId, List<String> memberIds) {
        List<String> members = requireMembers(memberIds);
        Map<String, Object> payload = Map.of("memberIds", members);
        HttpRequest httpRequest = jsonRequest(
                "/Groups/" + encodePath(groupId, "groupId") + "/members",
                "POST", payload, "add group members").build();
        return exchangePage(httpRequest, GroupMember.class, "add group members");
    }

    public void removeGroupMembers(String groupId, List<String> memberIds) {
        List<String> members = requireMembers(memberIds);
        String group = encodePath(groupId, "groupId");
        StringJoiner parameters = new StringJoiner("&", "?", "");
        for (String memberId : members) {
            parameters.add("memberIds=" + encodeQuery(memberId));
        }
        requireSuccess(execute(
                delete("/Groups/" + group + "/members" + parameters), "remove group members"),
                "remove group members");
    }

    public Page<Role> listRoles(String appId, int page, int size) {
        requirePage(page, size);
        Map<String, String> parameters = new LinkedHashMap<>();
        if (appId != null && !appId.isBlank()) {
            parameters.put("appId", appId);
        }
        parameters.put("page", Integer.toString(page));
        parameters.put("size", Integer.toString(size));
        return getPage("/Roles" + query(parameters), Role.class, "list roles");
    }

    public Page<Policy> listPolicies(int page, int size, String ptype) {
        requirePage(page, size);
        Map<String, String> parameters = pageParameters(page, size);
        if (ptype != null && !ptype.isBlank()) {
            parameters.put("ptype", ptype);
        }
        return getPage("/Policies" + query(parameters), Policy.class, "list policies");
    }

    public EnforceResult enforcePolicy(EnforceRequest request) {
        HttpRequest httpRequest = jsonRequest(
                "/Policies/enforce", "POST", request, "enforce policy").build();
        HttpResponse<String> response = execute(httpRequest, "enforce policy");
        requireSuccess(response, "enforce policy");
        String body = requireBody(response, "enforce policy");
        JsonNode payload;
        try {
            payload = objectMapper.readTree(body);
        } catch (JsonProcessingException exception) {
            throw new BrainIdCoreException(
                    0, null, "enforce policy returned an invalid JSON response", exception);
        }
        JsonNode allowed = payload.get("allowed");
        if (allowed == null || !allowed.isBoolean()) {
            throw new BrainIdCoreException(
                    0, null, "enforce policy response is missing the boolean allowed field");
        }
        return new EnforceResult(allowed.booleanValue());
    }

    private <T> Page<T> getPage(String path, Class<T> itemType, String operation) {
        return exchangePage(get(path), itemType, operation);
    }

    private <T> Page<T> exchangePage(
            HttpRequest request, Class<T> itemType, String operation) {
        JavaType type = objectMapper.getTypeFactory()
                .constructParametricType(Page.class, itemType);
        return exchange(request, type, operation);
    }

    private <T> T exchange(HttpRequest request, JavaType type, String operation) {
        HttpResponse<String> response = execute(request, operation);
        requireSuccess(response, operation);
        String body = requireBody(response, operation);
        try {
            T value = objectMapper.readValue(body, type);
            if (value == null) {
                throw new BrainIdCoreException(
                        0, null, operation + " returned a JSON null response");
            }
            return value;
        } catch (JsonProcessingException exception) {
            throw new BrainIdCoreException(
                    0, null, operation + " returned an invalid JSON response", exception);
        }
    }

    private HttpResponse<String> execute(HttpRequest request, String operation) {
        try {
            return httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new BrainIdCoreException(
                    0, null, operation + " was interrupted", exception);
        } catch (IOException exception) {
            throw new BrainIdCoreException(
                    0, null, operation + " failed before a response was received", exception);
        }
    }

    private void requireSuccess(HttpResponse<String> response, String operation) {
        int status = response.statusCode();
        if (status >= 200 && status < 300) {
            return;
        }
        throw problem(response, operation);
    }

    private BrainIdCoreException problem(HttpResponse<String> response, String operation) {
        int status = response.statusCode();
        String body = response.body();
        if (body == null || body.isBlank()) {
            return new BrainIdCoreException(status, null, null);
        }
        try {
            CoreProblem problem = objectMapper.readValue(body, CoreProblem.class);
            if (problem == null) {
                return new BrainIdCoreException(status, null, null);
            }
            String detail = text(problem.detail()) ? problem.detail()
                    : text(problem.title()) ? problem.title() : null;
            return new BrainIdCoreException(
                    status, text(problem.code()) ? problem.code() : null, detail);
        } catch (JsonProcessingException exception) {
            return new BrainIdCoreException(status, null, null, exception);
        }
    }

    private static String requireBody(HttpResponse<String> response, String operation) {
        String body = response.body();
        if (body == null || body.isBlank()) {
            throw new BrainIdCoreException(
                    0, null, operation + " returned an empty response body");
        }
        return body;
    }

    private HttpRequest.Builder jsonRequest(
            String path, String method, Object payload, String operation) {
        String body = writeJson(payload, operation);
        return request(path)
                .header("Content-Type", "application/json")
                .method(method,
                        HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
    }

    private HttpRequest get(String path) {
        return request(path).GET().build();
    }

    private HttpRequest delete(String path) {
        return request(path).DELETE().build();
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create(baseUri + path))
                .timeout(requestTimeout)
                .header("Accept", "application/json")
                .header("Authorization", basicAuthorization())
                .header("User-Agent", USER_AGENT);
    }

    private String basicAuthorization() {
        String credentials = appId + ':' + appSecret;
        return "Basic " + Base64.getEncoder()
                .encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }

    private String writeJson(Object payload, String operation) {
        if (payload == null) {
            throw new IllegalArgumentException(operation + " request is required");
        }
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(operation + " request could not be serialized",
                    exception);
        }
    }

    private static Map<String, String> pageParameters(int page, int size) {
        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put("page", Integer.toString(page));
        parameters.put("size", Integer.toString(size));
        return parameters;
    }

    private static String query(Map<String, String> parameters) {
        if (parameters.isEmpty()) {
            return "";
        }
        StringJoiner joiner = new StringJoiner("&");
        for (Map.Entry<String, String> entry : parameters.entrySet()) {
            joiner.add(encodeQuery(entry.getKey()) + "=" + encodeQuery(entry.getValue()));
        }
        return "?" + joiner;
    }

    private static String encodePath(String value, String name) {
        return encodeQuery(requireText(value, name)).replace("+", "%20");
    }

    private static String encodeQuery(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static List<String> requireMembers(List<String> memberIds) {
        if (memberIds == null || memberIds.isEmpty()) {
            throw new IllegalArgumentException("memberIds must not be empty");
        }
        List<String> members = new ArrayList<>(memberIds.size());
        for (String memberId : memberIds) {
            members.add(requireText(memberId, "memberId"));
        }
        return List.copyOf(members);
    }

    private static void requirePage(int page, int size) {
        if (page < 1) {
            throw new IllegalArgumentException("page must be at least 1: " + page);
        }
        if (size < 1) {
            throw new IllegalArgumentException("size must be at least 1: " + size);
        }
    }

    private static String requireAppId(String appId) {
        String value = requireText(appId, "appId");
        if (value.indexOf(':') >= 0) {
            throw new IllegalArgumentException("appId must not contain ':'");
        }
        return value;
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required");
        }
        return value;
    }

    private static boolean text(String value) {
        return value != null && !value.isBlank();
    }

    private static URI normalizeBaseUri(URI baseUri) {
        if (baseUri == null) {
            throw new IllegalArgumentException("baseUri is required");
        }
        // Userinfo is rejected first so no later error message can echo a credential.
        if (baseUri.getRawUserInfo() != null) {
            throw new IllegalArgumentException("baseUri must not contain userinfo");
        }
        if (!baseUri.isAbsolute()) {
            throw new IllegalArgumentException("baseUri must be absolute: " + baseUri);
        }
        String scheme = baseUri.getScheme().toLowerCase(Locale.ROOT);
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            throw new IllegalArgumentException("baseUri must use http or https: " + baseUri);
        }
        if (baseUri.getHost() == null) {
            throw new IllegalArgumentException("baseUri must contain a host: " + baseUri);
        }
        if (baseUri.getRawQuery() != null || baseUri.getRawFragment() != null) {
            throw new IllegalArgumentException(
                    "baseUri must not contain a query or fragment: " + baseUri);
        }
        String path = baseUri.getRawPath() == null ? "" : baseUri.getRawPath();
        while (path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        if (!path.endsWith(API_BASE_PATH)) {
            path = path + API_BASE_PATH;
        }
        return URI.create(scheme + "://" + baseUri.getRawAuthority() + path);
    }

    public static final class Builder {

        private URI baseUri;
        private String appId;
        private String appSecret;
        private Duration requestTimeout = Duration.ofSeconds(10);
        private Duration connectTimeout = Duration.ofSeconds(5);

        private Builder() {
        }

        public Builder baseUri(URI baseUri) {
            this.baseUri = baseUri;
            return this;
        }

        public Builder baseUri(String baseUri) {
            this.baseUri = URI.create(requireText(baseUri, "baseUri"));
            return this;
        }

        public Builder appId(String appId) {
            this.appId = appId;
            return this;
        }

        public Builder appSecret(String appSecret) {
            this.appSecret = appSecret;
            return this;
        }

        public Builder requestTimeout(Duration requestTimeout) {
            this.requestTimeout = requirePositive(requestTimeout, "requestTimeout");
            return this;
        }

        public Builder connectTimeout(Duration connectTimeout) {
            this.connectTimeout = requirePositive(connectTimeout, "connectTimeout");
            return this;
        }

        public BrainIdCoreClient build() {
            HttpClient httpClient = HttpClient.newBuilder()
                    .connectTimeout(connectTimeout)
                    // Redirects are not followed so the Basic credential is never replayed elsewhere.
                    .followRedirects(HttpClient.Redirect.NEVER)
                    .build();
            return new BrainIdCoreClient(
                    httpClient, baseUri, appId, appSecret, requestTimeout);
        }

        private static Duration requirePositive(Duration value, String name) {
            if (value == null || value.isZero() || value.isNegative()) {
                throw new IllegalArgumentException(name + " must be positive");
            }
            return value;
        }
    }
}