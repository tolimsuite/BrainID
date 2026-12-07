package cn.tolim.brainid.uc;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.event.EventPage;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.privacy.GdprRequest;
import cn.tolim.brainid.communal.data.idm.privacy.GdprRequestStatus;
import cn.tolim.brainid.communal.data.idm.privacy.GdprRequestStore;
import cn.tolim.brainid.communal.data.idm.privacy.GdprRequestType;
import cn.tolim.brainid.communal.data.idm.privacy.PrivacyExportService;
import cn.tolim.brainid.communal.data.idm.privacy.UserPrivacyExport;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class UcPrivacyService {

    private static final String EVENT_TYPE = "GDPR_REQUEST_CREATED";

    private static final String AGGREGATE = "gdpr_request";

    private final UserInfoService userInfoService;
    private final PrivacyExportService privacyExportService;
    private final GdprRequestStore gdprRequestStore;
    private final AuditEventPublisher auditEventPublisher;
    private final Clock clock;

    public UcPrivacyService(UserInfoService userInfoService,
                            PrivacyExportService privacyExportService,
                            GdprRequestStore gdprRequestStore,
                            AuditEventPublisher auditEventPublisher,
                            Clock clock) {
        this.userInfoService = userInfoService;
        this.privacyExportService = privacyExportService;
        this.gdprRequestStore = gdprRequestStore;
        this.auditEventPublisher = auditEventPublisher;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public UserPrivacyExport export(UserInfo currentUser) {
        return privacyExportService.export(requireUser(currentUser));
    }

    @Transactional
    public GdprRequest create(String type, Boolean confirm, UserInfo currentUser) {
        GdprRequestType requestType = type(type);
        if (requestType == GdprRequestType.DELETE && !Boolean.TRUE.equals(confirm)) {
            throw new ValidationException("GDPR_DELETE_CONFIRMATION_REQUIRED",
                    "Deletion requests require explicit confirmation");
        }
        UserInfo user = requireUser(currentUser);
        String instId = user.getInstId();
        if (gdprRequestStore.existsPending(instId, user.getId(), requestType)) {
            throw new ConflictException("GDPR_REQUEST_PENDING",
                    "A pending " + requestType.name() + " request already exists");
        }
        GdprRequest request = new GdprRequest(WebContext.genId(), instId, user.getId(),
                user.getUsername(), requestType, GdprRequestStatus.PENDING, clock.instant(),
                null, null);
        gdprRequestStore.insert(request);
        auditEventPublisher.publish(instId, user.getOrgId(), user.getId(), user.getUsername(),
                EVENT_TYPE, AGGREGATE, request.id(), Map.of("type", requestType.name()));
        return request;
    }

    @Transactional(readOnly = true)
    public UcPrivacyViews.RequestPage requests(Integer page, Integer size, String type,
                                               String status, UserInfo currentUser) {
        UserInfo user = requireUser(currentUser);
        int pageNumber = EventPage.pageNumber(page);
        int pageSize = EventPage.pageSize(size);
        GdprRequestType requestType = filterType(type);
        GdprRequestStatus requestStatus = status(status);
        // A null orgIds keeps the store scoped to the signed-in user only.
        List<UcPrivacyViews.RequestView> rows = gdprRequestStore
                .page(user.getInstId(), user.getId(), requestType, requestStatus, null,
                        (pageNumber - 1) * pageSize, pageSize)
                .stream()
                .map(UcPrivacyService::view)
                .toList();
        long total = gdprRequestStore.count(user.getInstId(), user.getId(), requestType,
                requestStatus, null);
        return new UcPrivacyViews.RequestPage(pageNumber, pageSize, total, rows);
    }

    @Transactional(readOnly = true)
    public UcPrivacyViews.RequestView get(String id, UserInfo currentUser) {
        UserInfo user = requireUser(currentUser);
        GdprRequest request = gdprRequestStore.findById(id, user.getInstId());
        if (request == null || !user.getId().equals(request.userId())) {
            throw new NotFoundException("GDPR_REQUEST_NOT_FOUND",
                    "GDPR request was not found: " + id);
        }
        return view(request);
    }

    private UserInfo requireUser(UserInfo currentUser) {
        UserInfo user = userInfoService.get(currentUser.getId(), currentUser.getInstId());
        if (user == null) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + currentUser.getId());
        }
        return user;
    }

    private static GdprRequestType type(String value) {
        try {
            return GdprRequestType.of(value);
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("GDPR_REQUEST_TYPE_INVALID",
                    "GDPR request type must be EXPORT or DELETE but was " + value.trim(),
                    exception);
        }
    }

    private static GdprRequestType filterType(String value) {
        return StringUtils.isBlank(value) ? null : type(value);
    }

    private static GdprRequestStatus status(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        try {
            return GdprRequestStatus.valueOf(normalized);
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("GDPR_REQUEST_STATUS_INVALID",
                    "GDPR request status must be PENDING or COMPLETED but was " + normalized,
                    exception);
        }
    }

    public static UcPrivacyViews.RequestView view(GdprRequest request) {
        return new UcPrivacyViews.RequestView(request.id(), request.type().name(),
                request.status().name(), request.requestedDate(), request.completedDate());
    }
}