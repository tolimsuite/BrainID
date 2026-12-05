package cn.tolim.brainid.mgpt.scimclient;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.syncclient.ScimAuthMode;
import cn.tolim.brainid.communal.data.syncclient.ScimClientService;
import cn.tolim.brainid.communal.data.syncclient.ScimConnection;
import cn.tolim.brainid.communal.data.syncclient.ScimConnectionRepository;
import cn.tolim.brainid.communal.data.syncclient.ScimConnectionTestResult;
import cn.tolim.brainid.communal.data.syncclient.ScimEndpointGuard;
import cn.tolim.brainid.communal.data.syncclient.ScimResourceType;
import cn.tolim.brainid.communal.data.syncclient.ScimRunResult;
import cn.tolim.brainid.communal.data.syncclient.ScimSyncLog;
import cn.tolim.brainid.communal.data.syncclient.ScimSyncLogRepository;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.Clock;
import java.util.List;
import java.util.Locale;

@Service
public class ScimConnectionApplicationService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final String MASK = "********";

    private final ScimConnectionRepository connectionRepository;
    private final ScimSyncLogRepository logRepository;
    private final ScimClientService clientService;
    private final ScimEndpointGuard endpointGuard;
    private final PasswordReciprocal passwordReciprocal;
    private final Clock clock;

    public ScimConnectionApplicationService(
            ScimConnectionRepository connectionRepository,
            ScimSyncLogRepository logRepository,
            ScimClientService clientService,
            ScimEndpointGuard endpointGuard,
            PasswordReciprocal passwordReciprocal,
            Clock clock) {
        this.connectionRepository = connectionRepository;
        this.logRepository = logRepository;
        this.clientService = clientService;
        this.endpointGuard = endpointGuard;
        this.passwordReciprocal = passwordReciprocal;
        this.clock = clock;
    }

    public ScimConnectionViews.ScimConnectionPage connections(Integer page, Integer size,
                                                              UserInfo currentUser) {
        int currentPage = page == null || page < 1 ? 1 : page;
        int pageSize = size == null || size < 1 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        long total = connectionRepository.count(currentUser.getInstId());
        List<ScimConnectionViews.ScimConnectionView> rows =
                connectionRepository.page(currentUser.getInstId(),
                                (currentPage - 1) * pageSize, pageSize)
                        .stream()
                        .map(ScimConnectionApplicationService::view)
                        .toList();
        return new ScimConnectionViews.ScimConnectionPage(currentPage, pageSize, total, rows);
    }

    public ScimConnectionViews.ScimConnectionView connection(String id, UserInfo currentUser) {
        return view(requireConnection(id, currentUser));
    }

    @Transactional
    public ScimConnectionViews.ScimConnectionView create(
            ScimConnectionViews.ScimConnectionRequest request, UserInfo currentUser) {
        ScimAuthMode authMode = parseAuthMode(request.authMode());
        String token = encode(request.token());
        String password = encode(request.password());
        requireCredentials(authMode, request.username(), token, password);
        URI endpoint = endpointGuard.requireAllowed(request.endpoint());
        ScimConnection stored = connectionRepository.insert(new ScimConnection(
                null,
                currentUser.getInstId(),
                request.name().trim(),
                endpoint.toString(),
                authMode,
                token,
                StringUtils.trimToNull(request.username()),
                password,
                Boolean.TRUE.equals(request.enabled()),
                null,
                null,
                currentUser.getUsername(),
                clock.instant()));
        return view(stored);
    }

    @Transactional
    public ScimConnectionViews.ScimConnectionView update(
            String id, ScimConnectionViews.ScimConnectionRequest request, UserInfo currentUser) {
        ScimConnection existing = requireConnection(id, currentUser);
        ScimAuthMode authMode = parseAuthMode(request.authMode());
        String token = StringUtils.isBlank(request.token())
                ? existing.token() : encode(request.token());
        String password = StringUtils.isBlank(request.password())
                ? existing.password() : encode(request.password());
        requireCredentials(authMode, request.username(), token, password);
        URI endpoint = endpointGuard.requireAllowed(request.endpoint());
        ScimConnection stored = connectionRepository.update(new ScimConnection(
                existing.id(),
                existing.instId(),
                request.name().trim(),
                endpoint.toString(),
                authMode,
                token,
                StringUtils.trimToNull(request.username()),
                password,
                Boolean.TRUE.equals(request.enabled()),
                existing.lastRun(),
                existing.status(),
                existing.createdBy(),
                existing.createdDate()));
        return view(stored);
    }

    @Transactional
    public void delete(String id, UserInfo currentUser) {
        if (!connectionRepository.delete(currentUser.getInstId(), id)) {
            throw new NotFoundException("SCIM_CONNECTION_NOT_FOUND",
                    "SCIM connection was not found: " + id);
        }
    }

    public ScimConnectionViews.ScimTestResult test(String id, UserInfo currentUser) {
        ScimConnectionTestResult result = clientService.test(reveal(requireConnection(id, currentUser)));
        return new ScimConnectionViews.ScimTestResult(
                result.reachable(), result.statusCode(), result.message());
    }

    public ScimConnectionViews.ScimRunResponse run(String id, String resource,
                                                   UserInfo currentUser) {
        ScimResourceType resourceType = parseResource(resource);
        List<ScimRunResult> results = clientService.run(
                reveal(requireConnection(id, currentUser)), resourceType);
        List<ScimConnectionViews.ScimRunRow> rows = results.stream()
                .map(result -> new ScimConnectionViews.ScimRunRow(
                        result.resource().name(),
                        result.status(),
                        result.created(),
                        result.updated(),
                        result.skipped(),
                        result.failed(),
                        result.message()))
                .toList();
        return new ScimConnectionViews.ScimRunResponse(id, rows);
    }

    public ScimConnectionViews.ScimLogPage logs(String id, Integer page, Integer size,
                                                UserInfo currentUser) {
        requireConnection(id, currentUser);
        int currentPage = page == null || page < 1 ? 1 : page;
        int pageSize = size == null || size < 1 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        long total = logRepository.count(currentUser.getInstId(), id);
        List<ScimConnectionViews.ScimLogRow> rows = logRepository.page(
                        currentUser.getInstId(), id, (currentPage - 1) * pageSize, pageSize)
                .stream()
                .map(ScimConnectionApplicationService::logRow)
                .toList();
        return new ScimConnectionViews.ScimLogPage(currentPage, pageSize, total, rows);
    }

    private ScimConnection requireConnection(String id, UserInfo currentUser) {
        ScimConnection connection = connectionRepository.find(currentUser.getInstId(), id);
        if (connection == null) {
            throw new NotFoundException("SCIM_CONNECTION_NOT_FOUND",
                    "SCIM connection was not found: " + id);
        }
        return connection;
    }

    private ScimConnection reveal(ScimConnection connection) {
        return new ScimConnection(
                connection.id(),
                connection.instId(),
                connection.name(),
                connection.endpoint(),
                connection.authMode(),
                decode(connection.token()),
                connection.username(),
                decode(connection.password()),
                connection.enabled(),
                connection.lastRun(),
                connection.status(),
                connection.createdBy(),
                connection.createdDate());
    }

    private static ScimAuthMode parseAuthMode(String authMode) {
        try {
            return ScimAuthMode.valueOf(authMode.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("SCIM_AUTH_MODE_INVALID",
                    "Unsupported SCIM authentication mode: " + authMode, exception);
        }
    }

    private static ScimResourceType parseResource(String resource) {
        try {
            return ScimResourceType.valueOf(resource.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("SCIM_RESOURCE_INVALID",
                    "Unsupported SCIM resource: " + resource, exception);
        }
    }

    private static void requireCredentials(ScimAuthMode authMode, String username,
                                           String token, String password) {
        if (authMode == ScimAuthMode.BEARER && StringUtils.isBlank(token)) {
            throw new ValidationException("SCIM_CREDENTIALS_REQUIRED",
                    "BEARER authentication requires a token");
        }
        if (authMode == ScimAuthMode.BASIC
                && (StringUtils.isBlank(username) || StringUtils.isBlank(password))) {
            throw new ValidationException("SCIM_CREDENTIALS_REQUIRED",
                    "BASIC authentication requires a username and a password");
        }
    }

    private String encode(String secret) {
        return StringUtils.isBlank(secret) ? null : passwordReciprocal.encode(secret);
    }

    private String decode(String secret) {
        return StringUtils.isBlank(secret) ? null : passwordReciprocal.decoder(secret);
    }

    private static String masked(String secret) {
        return StringUtils.isBlank(secret) ? null : MASK;
    }

    private static ScimConnectionViews.ScimConnectionView view(ScimConnection connection) {
        return new ScimConnectionViews.ScimConnectionView(
                connection.id(),
                connection.name(),
                connection.endpoint(),
                connection.authMode().name(),
                masked(connection.token()),
                connection.username(),
                masked(connection.password()),
                connection.enabled(),
                connection.lastRun(),
                connection.status(),
                connection.createdBy(),
                connection.createdDate());
    }

    private static ScimConnectionViews.ScimLogRow logRow(ScimSyncLog log) {
        return new ScimConnectionViews.ScimLogRow(
                log.id(),
                log.resource().name(),
                log.status(),
                log.created(),
                log.updated(),
                log.skipped(),
                log.failed(),
                log.message(),
                log.createdDate());
    }
}