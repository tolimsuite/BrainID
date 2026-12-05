package cn.tolim.brainid.communal.data.syncclient;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

@Service
public class ScimClientService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ScimClientService.class);

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);
    private static final String USERS_PATH = "/Users";
    private static final String GROUPS_PATH = "/Groups";
    private static final String SERVICE_PROVIDER_CONFIG_PATH = "/ServiceProviderConfig";
    private static final String CONTENT_TYPE = "application/scim+json";
    private static final String STATUS_SUCCESS = "SUCCESS";
    private static final String STATUS_PARTIAL = "PARTIAL";
    private static final String STATUS_FAILED = "FAILED";
    private static final int EXCERPT_MAX_LENGTH = 160;

    private static final ObjectMapper OBJECT_MAPPER = objectMapper();

    private final HttpClient httpClient;
    private final ScimEndpointGuard endpointGuard;
    private final ScimDirectoryRepository directoryRepository;
    private final ScimSyncStateRepository stateRepository;
    private final ScimSyncLogRepository logRepository;
    private final ScimConnectionRepository connectionRepository;
    private final Clock clock;

    public ScimClientService(ScimEndpointGuard endpointGuard,
                             ScimDirectoryRepository directoryRepository,
                             ScimSyncStateRepository stateRepository,
                             ScimSyncLogRepository logRepository,
                             ScimConnectionRepository connectionRepository,
                             Clock clock) {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        this.endpointGuard = endpointGuard;
        this.directoryRepository = directoryRepository;
        this.stateRepository = stateRepository;
        this.logRepository = logRepository;
        this.connectionRepository = connectionRepository;
        this.clock = clock;
    }

    private static ObjectMapper objectMapper() {
        ObjectMapper mapper = JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build();
        // SCIM payloads omit empty optional attributes instead of sending null or empty collections
        mapper.setDefaultPropertyInclusion(JsonInclude.Value.ALL_NON_EMPTY);
        return mapper;
    }

    public ScimConnectionTestResult test(ScimConnection connection) {
        URI uri = serviceProviderConfigUri(endpointGuard.requireAllowed(connection.endpoint()));
        try {
            HttpResult result = exchange(connection, uri, "GET", null);
            if (result.isSuccess()) {
                return new ScimConnectionTestResult(true, result.status(),
                        "The SCIM ServiceProviderConfig endpoint is reachable");
            }
            return new ScimConnectionTestResult(false, result.status(), describe(result));
        } catch (IOException exception) {
            return new ScimConnectionTestResult(false, 0, sanitize(exception));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("SCIM connection test was interrupted", exception);
        }
    }

    public List<ScimRunResult> run(ScimConnection connection, ScimResourceType resource) {
        URI base = endpointGuard.requireAllowed(connection.endpoint());
        List<ScimResourceType> resources = resource == ScimResourceType.ALL
                ? List.of(ScimResourceType.USERS, ScimResourceType.GROUPS)
                : List.of(resource);
        List<ScimRunResult> results = new ArrayList<>(resources.size());
        for (ScimResourceType current : resources) {
            results.add(runResource(connection, base, current));
        }
        return results;
    }

    private ScimRunResult runResource(ScimConnection connection, URI base,
                                      ScimResourceType resource) {
        Instant runStart = clock.instant();
        ScimSyncState state = stateRepository.find(
                connection.instId(), connection.id(), resource);
        Instant modifiedSince = parseStoredInstant(connection, state);
        ScimRunCounters counters = new ScimRunCounters();
        URI resourceUri = resourceUri(base, resource);
        boolean aborted = false;
        try {
            if (resource == ScimResourceType.USERS) {
                for (ScimUserSource user : directoryRepository.findUsers(
                        connection.instId(), modifiedSince)) {
                    upsert(connection, resourceUri, user.id(),
                            ScimMapper.toUserPayload(user), counters);
                }
            } else {
                for (ScimGroupSource group : directoryRepository.findGroups(
                        connection.instId(), modifiedSince)) {
                    upsert(connection, resourceUri, group.id(),
                            ScimMapper.toGroupPayload(group), counters);
                }
            }
        } catch (IOException exception) {
            aborted = true;
            counters.fail(sanitize(exception));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("SCIM synchronization was interrupted", exception);
        }
        String status = aborted ? STATUS_FAILED
                : counters.failed == 0 ? STATUS_SUCCESS : STATUS_PARTIAL;
        String message = counters.message();
        Instant finishedAt = clock.instant();
        logRepository.insert(new ScimSyncLog(
                null,
                connection.instId(),
                connection.id(),
                resource,
                status,
                counters.created,
                counters.updated,
                counters.skipped,
                counters.failed,
                message,
                finishedAt));
        connectionRepository.markRun(connection.instId(), connection.id(), status, finishedAt);
        if (STATUS_SUCCESS.equals(status)) {
            stateRepository.save(connection.instId(), connection.id(), resource,
                    runStart.toString(), finishedAt);
        }
        LOGGER.info("SCIM push finished, connectionId={}, resource={}, status={},"
                        + " created={}, updated={}, skipped={}, failed={}",
                connection.id(), resource, status, counters.created, counters.updated,
                counters.skipped, counters.failed);
        return new ScimRunResult(connection.id(), resource, status, counters.created,
                counters.updated, counters.skipped, counters.failed, message);
    }

    private void upsert(ScimConnection connection, URI resourceUri, String externalId,
                        Object payload, ScimRunCounters counters)
            throws IOException, InterruptedException {
        if (externalId == null || externalId.isBlank()) {
            counters.skipped++;
            return;
        }
        try {
            String remoteId = findRemoteId(connection, resourceUri, externalId);
            if (remoteId == null) {
                create(connection, resourceUri, externalId, payload, counters);
                return;
            }
            HttpResult replaced = exchange(connection,
                    itemUri(resourceUri, remoteId), "PUT", payload);
            if (replaced.isSuccess()) {
                counters.updated++;
                return;
            }
            if (replaced.status() == 404) {
                create(connection, resourceUri, externalId, payload, counters);
                return;
            }
            counters.fail(describe(replaced));
        } catch (ScimRequestException exception) {
            counters.fail(exception.getMessage());
        }
    }

    private void create(ScimConnection connection, URI resourceUri, String externalId,
                        Object payload, ScimRunCounters counters)
            throws IOException, InterruptedException {
        HttpResult created = exchange(connection, resourceUri, "POST", payload);
        if (created.isSuccess()) {
            counters.created++;
            return;
        }
        if (created.status() == 409) {
            // a uniqueness conflict means the remote resource exists, so the conflict is retried as a replace
            try {
                String remoteId = findRemoteId(connection, resourceUri, externalId);
                if (remoteId != null) {
                    HttpResult replaced = exchange(connection,
                            itemUri(resourceUri, remoteId), "PUT", payload);
                    if (replaced.isSuccess()) {
                        counters.updated++;
                        return;
                    }
                    counters.fail(describe(replaced));
                    return;
                }
            } catch (ScimRequestException exception) {
                counters.fail(exception.getMessage());
                return;
            }
        }
        counters.fail(describe(created));
    }

    private String findRemoteId(ScimConnection connection, URI resourceUri, String externalId)
            throws IOException, InterruptedException {
        HttpResult result = exchange(connection, lookupUri(resourceUri, externalId), "GET", null);
        if (result.status() == 404) {
            return null;
        }
        if (!result.isSuccess()) {
            throw new ScimRequestException(describe(result));
        }
        return parseRemoteId(result.body());
    }

    private HttpResult exchange(ScimConnection connection, URI uri, String method, Object payload)
            throws IOException, InterruptedException {
        HttpRequest.Builder builder = request(connection, uri);
        if (payload == null) {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", CONTENT_TYPE);
            builder.method(method, HttpRequest.BodyPublishers.ofString(
                    OBJECT_MAPPER.writeValueAsString(payload), StandardCharsets.UTF_8));
        }
        HttpResponse<String> response = httpClient.send(
                builder.build(), HttpResponse.BodyHandlers.ofString());
        return new HttpResult(response.statusCode(), response.body());
    }

    private static HttpRequest.Builder request(ScimConnection connection, URI uri) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", CONTENT_TYPE);
        if (connection.authMode() == ScimAuthMode.BEARER) {
            builder.header("Authorization", "Bearer " + connection.token());
        } else {
            String credentials = connection.username() + ":" + connection.password();
            builder.header("Authorization", "Basic " + Base64.getEncoder()
                    .encodeToString(credentials.getBytes(StandardCharsets.UTF_8)));
        }
        return builder;
    }

    private static String parseRemoteId(String body) {
        JsonNode resources = readTree(body).path("Resources");
        if (!resources.isArray() || resources.isEmpty()) {
            return null;
        }
        String id = resources.get(0).path("id").asText("");
        return id.isBlank() ? null : id;
    }

    private static JsonNode readTree(String body) {
        try {
            return OBJECT_MAPPER.readTree(body);
        } catch (IOException exception) {
            throw new ScimRequestException("SCIM response is not valid JSON", exception);
        }
    }

    private static Instant parseStoredInstant(ScimConnection connection, ScimSyncState state) {
        if (state == null || state.lastValue() == null || state.lastValue().isBlank()) {
            return null;
        }
        try {
            return Instant.parse(state.lastValue());
        } catch (DateTimeParseException exception) {
            throw new IllegalStateException("Stored SCIM synchronization state for connection "
                    + connection.id() + " is not a timestamp: " + state.lastValue(), exception);
        }
    }

    private static URI resourceUri(URI base, ScimResourceType resource) {
        String path = resource == ScimResourceType.USERS ? USERS_PATH : GROUPS_PATH;
        String basePath = base.toString();
        if (endsWithIgnoreCase(basePath, path)) {
            return base;
        }
        return URI.create(basePath + path);
    }

    private static URI serviceProviderConfigUri(URI base) {
        String basePath = base.toString();
        if (endsWithIgnoreCase(basePath, SERVICE_PROVIDER_CONFIG_PATH)) {
            return base;
        }
        return URI.create(basePath + SERVICE_PROVIDER_CONFIG_PATH);
    }

    private static URI itemUri(URI resourceUri, String remoteId) {
        return URI.create(resourceUri + "/"
                + URLEncoder.encode(remoteId, StandardCharsets.UTF_8));
    }

    private static URI lookupUri(URI resourceUri, String externalId) {
        String filter = "externalId eq \"" + ScimMapper.escapeFilterValue(externalId) + "\"";
        return URI.create(resourceUri + "?filter="
                + URLEncoder.encode(filter, StandardCharsets.UTF_8));
    }

    private static boolean endsWithIgnoreCase(String value, String suffix) {
        return value.length() >= suffix.length()
                && value.regionMatches(true, value.length() - suffix.length(),
                suffix, 0, suffix.length());
    }

    private static String describe(HttpResult result) {
        String body = excerpt(result.body());
        return body.isEmpty()
                ? "HTTP " + result.status()
                : "HTTP " + result.status() + ": " + body;
    }

    private static String excerpt(String body) {
        if (body == null || body.isBlank()) {
            return "";
        }
        String flattened = body.replaceAll("\\s+", " ").trim();
        return flattened.length() <= EXCERPT_MAX_LENGTH
                ? flattened
                : flattened.substring(0, EXCERPT_MAX_LENGTH) + "...";
    }

    private static String sanitize(IOException exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank()
                ? "SCIM request failed with " + exception.getClass().getSimpleName()
                : "SCIM request failed: " + message;
    }

    private record HttpResult(int status, String body) {

        private boolean isSuccess() {
            return status >= 200 && status < 300;
        }
    }

    private static final class ScimRunCounters {

        private int created;
        private int updated;
        private int skipped;
        private int failed;
        private String firstFailure;

        private void fail(String message) {
            failed++;
            if (firstFailure == null) {
                firstFailure = message;
            }
        }

        private String message() {
            if (failed == 0) {
                return null;
            }
            return "failed=" + failed + "; first failure: " + firstFailure;
        }
    }

    private static final class ScimRequestException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        private ScimRequestException(String message) {
            super(message);
        }

        private ScimRequestException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}