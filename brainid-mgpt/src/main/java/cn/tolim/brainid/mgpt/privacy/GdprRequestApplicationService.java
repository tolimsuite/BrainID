package cn.tolim.brainid.mgpt.privacy;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.ActorResolver;
import cn.tolim.brainid.communal.data.eventsourcing.user.UserCommandService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.privacy.GdprRequest;
import cn.tolim.brainid.communal.data.idm.privacy.GdprRequestStatus;
import cn.tolim.brainid.communal.data.idm.privacy.GdprRequestStore;
import cn.tolim.brainid.communal.data.idm.privacy.GdprRequestType;
import cn.tolim.brainid.communal.data.idm.privacy.PrivacyExportService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.mgpt.authorization.ConsoleScopeGuard;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.mgpt.support.PageWindow;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class GdprRequestApplicationService {

    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    private static final String AGGREGATE = "gdpr_request";

    private final GdprRequestStore gdprRequestStore;
    private final UserInfoService userInfoService;
    private final ConsoleScopeGuard scopeGuard;
    private final PrivacyExportService privacyExportService;
    private final UserCommandService userCommandService;
    private final ActorResolver actorResolver;
    private final AuditEventPublisher auditEventPublisher;
    private final Clock clock;

    public GdprRequestApplicationService(GdprRequestStore gdprRequestStore,
                                         UserInfoService userInfoService,
                                         ConsoleScopeGuard scopeGuard,
                                         PrivacyExportService privacyExportService,
                                         UserCommandService userCommandService,
                                         ActorResolver actorResolver,
                                         AuditEventPublisher auditEventPublisher,
                                         Clock clock) {
        this.gdprRequestStore = gdprRequestStore;
        this.userInfoService = userInfoService;
        this.scopeGuard = scopeGuard;
        this.privacyExportService = privacyExportService;
        this.userCommandService = userCommandService;
        this.actorResolver = actorResolver;
        this.auditEventPublisher = auditEventPublisher;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResult<PrivacyViews.GdprRequestView> fetch(PrivacyViews.GdprRequestQuery query,
                                                          UserInfo currentUser) {
        PageWindow window = PageWindow.of(query.page(), query.size());
        Set<String> orgIds = orgIds(currentUser);
        if (orgIds != null && orgIds.isEmpty()) {
            return new PageResult<>(window.page(), 0, 0, 0, List.of());
        }
        GdprRequestType type = type(query.type());
        GdprRequestStatus status = status(query.status());
        String instId = currentUser.getInstId();
        List<PrivacyViews.GdprRequestView> rows = gdprRequestStore
                .page(instId, query.userId(), type, status, orgIds, window.offset(), window.size())
                .stream()
                .map(GdprRequestApplicationService::view)
                .toList();
        long records = gdprRequestStore.count(instId, query.userId(), type, status, orgIds);
        int totalPages = window.totalPages(records);
        return new PageResult<>(window.page(), totalPages, totalPages, records, rows);
    }

    @Transactional(readOnly = true)
    public PrivacyViews.GdprRequestDetail get(String id, UserInfo currentUser) {
        GdprRequest request = require(id, currentUser);
        requireAccess(request, currentUser);
        return detail(request);
    }

    @Transactional
    public PrivacyViews.GdprRequestDetail execute(String id, UserInfo currentUser) {
        GdprRequest request = require(id, currentUser);
        requireAccess(request, currentUser);
        if (request.status() != GdprRequestStatus.PENDING) {
            throw new ConflictException("GDPR_REQUEST_NOT_PENDING",
                    "The GDPR request is not pending: " + id);
        }
        UserInfo user = requireUser(request);
        String detail = switch (request.type()) {
            case EXPORT -> exportDetail(user);
            case DELETE -> deleteDetail(user, currentUser);
        };
        Instant completedDate = clock.instant();
        if (!gdprRequestStore.complete(request.id(), request.instId(), completedDate, detail)) {
            throw new ConflictException("GDPR_REQUEST_NOT_PENDING",
                    "The GDPR request is not pending: " + id);
        }
        auditEventPublisher.publish(request.instId(), user.getOrgId(), currentUser.getId(),
                currentUser.getUsername(), completionEvent(request.type()), AGGREGATE,
                request.id(), Map.of("userId", user.getId()));
        return new PrivacyViews.GdprRequestDetail(request.id(), request.userId(),
                request.username(), request.type().name(), GdprRequestStatus.COMPLETED.name(),
                request.requestedDate(), completedDate, detail);
    }

    private String exportDetail(UserInfo user) {
        try {
            return MAPPER.writeValueAsString(privacyExportService.export(user));
        } catch (JacksonException exception) {
            throw new IllegalStateException(
                    "GDPR export cannot be written as JSON for user " + user.getId(), exception);
        }
    }

    private String deleteDetail(UserInfo user, UserInfo currentUser) {
        Actor actor = actorResolver.resolve();
        userCommandService.updateStatus(user.getInstId(), user, ConstsStatus.DELETE, actor);
        return writeDetail(Map.of("softDeleted", true, "deletedAt", clock.instant(),
                "executedBy", currentUser.getUsername()));
    }

    private static String writeDetail(Map<String, Object> detail) {
        try {
            return MAPPER.writeValueAsString(detail);
        } catch (JacksonException exception) {
            throw new IllegalStateException("GDPR request detail cannot be written as JSON",
                    exception);
        }
    }

    private static String completionEvent(GdprRequestType type) {
        return type == GdprRequestType.EXPORT
                ? "GDPR_EXPORT_COMPLETED" : "GDPR_DELETE_COMPLETED";
    }

    private GdprRequest require(String id, UserInfo currentUser) {
        GdprRequest request = gdprRequestStore.findById(id, currentUser.getInstId());
        if (request == null) {
            throw new NotFoundException("GDPR_REQUEST_NOT_FOUND",
                    "GDPR request was not found: " + id);
        }
        return request;
    }

    private void requireAccess(GdprRequest request, UserInfo currentUser) {
        if (scopeGuard.isInstanceAdmin(currentUser)) {
            return;
        }
        UserInfo user = userInfoService.get(request.userId(), request.instId());
        if (user == null) {
            throw new NotFoundException("GDPR_REQUEST_NOT_FOUND",
                    "GDPR request was not found: " + request.id());
        }
        scopeGuard.requireUserScope(currentUser, user);
    }

    private UserInfo requireUser(GdprRequest request) {
        UserInfo user = userInfoService.get(request.userId(), request.instId());
        if (user == null) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + request.userId());
        }
        return user;
    }

    private Set<String> orgIds(UserInfo currentUser) {
        return scopeGuard.isInstanceAdmin(currentUser) ? null : scopeGuard.orgScopes(currentUser);
    }

    private static GdprRequestType type(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        try {
            return GdprRequestType.of(value);
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("GDPR_REQUEST_TYPE_INVALID",
                    "GDPR request type must be EXPORT or DELETE but was "
                            + value.trim().toUpperCase(Locale.ROOT), exception);
        }
    }

    private static GdprRequestStatus status(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        try {
            return GdprRequestStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("GDPR_REQUEST_STATUS_INVALID",
                    "GDPR request status must be PENDING or COMPLETED but was "
                            + value.trim().toUpperCase(Locale.ROOT), exception);
        }
    }

    private static PrivacyViews.GdprRequestView view(GdprRequest request) {
        return new PrivacyViews.GdprRequestView(request.id(), request.userId(),
                request.username(), request.type().name(), request.status().name(),
                request.requestedDate(), request.completedDate());
    }

    private static PrivacyViews.GdprRequestDetail detail(GdprRequest request) {
        return new PrivacyViews.GdprRequestDetail(request.id(), request.userId(),
                request.username(), request.type().name(), request.status().name(),
                request.requestedDate(), request.completedDate(), request.detail());
    }
}