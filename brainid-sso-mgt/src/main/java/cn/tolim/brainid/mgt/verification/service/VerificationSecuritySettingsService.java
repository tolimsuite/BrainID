package cn.tolim.brainid.mgt.verification.service;

import java.util.Map;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.mgt.verification.persistence.VerificationSecuritySettingsEntity;
import cn.tolim.brainid.mgt.verification.persistence.VerificationSecuritySettingsMapper;
import cn.tolim.brainid.mgt.verification.web.VerificationSecuritySettingsUpdateRequest;
import cn.tolim.brainid.mgt.verification.web.VerificationSecuritySettingsView;

public class VerificationSecuritySettingsService {

    private static final long SINGLETON_ID = 1L;

    private final VerificationSecuritySettingsMapper mapper;
    private final AuditRecorder audit;

    public VerificationSecuritySettingsService(
            VerificationSecuritySettingsMapper mapper, AuditRecorder audit) {
        this.mapper = mapper;
        this.audit = audit;
    }

    public VerificationSecuritySettingsView get() {
        VerificationSecuritySettingsEntity entity = mapper.selectById(SINGLETON_ID);
        return entity == null ? toView(defaults()) : toView(entity);
    }

    public VerificationSecuritySettingsView update(VerificationSecuritySettingsUpdateRequest request) {
        VerificationSecuritySettingsEntity existing = mapper.selectById(SINGLETON_ID);
        VerificationSecuritySettingsEntity entity =
                existing == null ? new VerificationSecuritySettingsEntity() : existing;
        entity.setId(SINGLETON_ID);
        entity.setIpDailyLimit(request.ipDailyLimit());
        entity.setSmsDailyLimit(request.smsDailyLimit());
        entity.setEmailDailyLimit(request.emailDailyLimit());
        entity.setSendIntervalSeconds(request.sendIntervalSeconds());
        entity.setCodeTtlSeconds(request.codeTtlSeconds());
        entity.setMaxAttempts(request.maxAttempts());
        if (existing == null) {
            mapper.insert(entity);
        } else if (mapper.updateById(entity) != 1) {
            throw new IllegalStateException("verification security settings were modified concurrently");
        }
        audit.record("VERIFICATION_SECURITY_UPDATED", AuditOutcome.SUCCESS, "verification", "security",
                Map.of(
                        "ipDailyLimit", request.ipDailyLimit(),
                        "smsDailyLimit", request.smsDailyLimit(),
                        "emailDailyLimit", request.emailDailyLimit(),
                        "sendIntervalSeconds", request.sendIntervalSeconds(),
                        "codeTtlSeconds", request.codeTtlSeconds(),
                        "maxAttempts", request.maxAttempts()));
        return toView(entity);
    }

    private static VerificationSecuritySettingsEntity defaults() {
        VerificationSecuritySettingsEntity entity = new VerificationSecuritySettingsEntity();
        entity.setIpDailyLimit(100);
        entity.setSmsDailyLimit(50);
        entity.setEmailDailyLimit(50);
        entity.setSendIntervalSeconds(60);
        entity.setCodeTtlSeconds(300);
        entity.setMaxAttempts(5);
        return entity;
    }

    private static VerificationSecuritySettingsView toView(VerificationSecuritySettingsEntity entity) {
        return new VerificationSecuritySettingsView(
                entity.getIpDailyLimit(),
                entity.getSmsDailyLimit(),
                entity.getEmailDailyLimit(),
                entity.getSendIntervalSeconds(),
                entity.getCodeTtlSeconds(),
                entity.getMaxAttempts());
    }
}