package cn.tolim.brainid.mgt.openplatform.service;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.mgt.openplatform.persistence.OpenAppSettingsEntity;
import cn.tolim.brainid.mgt.openplatform.persistence.OpenAppSettingsMapper;
import cn.tolim.brainid.mgt.openplatform.web.OpenAppSettingsUpdateRequest;
import cn.tolim.brainid.mgt.openplatform.web.OpenAppSettingsView;

public class OpenAppSettingsService {

    private static final long SINGLETON_ID = 1L;
    private static final Set<String> REVIEW_POLICIES = Set.of("auto_approve", "manual", "auto_reject");
    private static final Set<String> REFRESH_STRATEGIES = Set.of("rotate", "reuse");

    private final OpenAppSettingsMapper mapper;
    private final AuditRecorder audit;

    public OpenAppSettingsService(OpenAppSettingsMapper mapper, AuditRecorder audit) {
        this.mapper = mapper;
        this.audit = audit;
    }

    public OpenAppSettingsView get() {
        OpenAppSettingsEntity entity = mapper.selectById(SINGLETON_ID);
        return entity == null ? toView(defaults()) : toView(entity);
    }

    public OpenAppSettingsView update(OpenAppSettingsUpdateRequest request) {
        String reviewPolicy = enumValue("reviewPolicy", request.reviewPolicy(), REVIEW_POLICIES);
        String refreshStrategy = enumValue(
                "refreshTokenStrategy", request.refreshTokenStrategy(), REFRESH_STRATEGIES);
        OpenAppSettingsEntity existing = mapper.selectById(SINGLETON_ID);
        OpenAppSettingsEntity entity = existing == null ? new OpenAppSettingsEntity() : existing;
        entity.setId(SINGLETON_ID);
        entity.setShowInPlatformCenter(request.showInPlatformCenter());
        entity.setApplicationQuota(request.applicationQuota());
        entity.setQualificationRequired(request.qualificationRequired());
        entity.setQualificationPrompt(text(request.qualificationPrompt()));
        entity.setReviewPolicy(reviewPolicy);
        entity.setRejectionMessage(text(request.rejectionMessage()));
        entity.setRefreshTokenStrategy(refreshStrategy);
        entity.setAccessTokenTtlSeconds(request.accessTokenTtlSeconds());
        entity.setRefreshTokenTtlSeconds(request.refreshTokenTtlSeconds());
        entity.setClientTokenTtlSeconds(request.clientTokenTtlSeconds());
        entity.setLowerClientTokenTtlSeconds(request.lowerClientTokenTtlSeconds());
        if (existing == null) {
            mapper.insert(entity);
        } else if (mapper.updateById(entity) != 1) {
            throw new IllegalStateException("open application settings were modified concurrently");
        }
        audit.record("OPEN_APP_SETTINGS_UPDATED", AuditOutcome.SUCCESS, "platform", "open-apps",
                Map.of(
                        "applicationQuota", request.applicationQuota(),
                        "reviewPolicy", reviewPolicy,
                        "refreshTokenStrategy", refreshStrategy,
                        "showInPlatformCenter", request.showInPlatformCenter()));
        return toView(entity);
    }

    private static OpenAppSettingsEntity defaults() {
        OpenAppSettingsEntity entity = new OpenAppSettingsEntity();
        entity.setShowInPlatformCenter(true);
        entity.setApplicationQuota(20);
        entity.setQualificationRequired(true);
        entity.setQualificationPrompt("");
        entity.setReviewPolicy("manual");
        entity.setRejectionMessage("");
        entity.setRefreshTokenStrategy("reuse");
        entity.setAccessTokenTtlSeconds(7200);
        entity.setRefreshTokenTtlSeconds(2_592_000);
        entity.setClientTokenTtlSeconds(7200);
        entity.setLowerClientTokenTtlSeconds(7200);
        return entity;
    }

    private static OpenAppSettingsView toView(OpenAppSettingsEntity entity) {
        return new OpenAppSettingsView(
                entity.isShowInPlatformCenter(),
                entity.getApplicationQuota(),
                entity.isQualificationRequired(),
                entity.getQualificationPrompt() == null ? "" : entity.getQualificationPrompt(),
                entity.getReviewPolicy(),
                entity.getRejectionMessage() == null ? "" : entity.getRejectionMessage(),
                entity.getRefreshTokenStrategy(),
                entity.getAccessTokenTtlSeconds(),
                entity.getRefreshTokenTtlSeconds(),
                entity.getClientTokenTtlSeconds(),
                entity.getLowerClientTokenTtlSeconds());
    }

    private static String enumValue(String field, String value, Set<String> supported) {
        String normalized = value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
        if (!supported.contains(normalized)) {
            throw invalid(field + " must be one of " + String.join(", ", supported));
        }
        return normalized;
    }

    private static String text(String value) {
        return value == null ? "" : value.strip();
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }
}