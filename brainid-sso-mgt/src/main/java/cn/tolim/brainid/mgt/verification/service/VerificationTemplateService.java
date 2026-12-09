package cn.tolim.brainid.mgt.verification.service;

import java.util.List;
import java.util.Map;
import java.util.Set;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.mgt.verification.persistence.VerificationTemplateEntity;
import cn.tolim.brainid.mgt.verification.persistence.VerificationTemplateMapper;
import cn.tolim.brainid.mgt.verification.web.VerificationTemplateUpdateRequest;
import cn.tolim.brainid.mgt.verification.web.VerificationTemplateView;

public class VerificationTemplateService {

    public static final List<String> BUSINESSES = List.of(
            "sms_login", "sms_bind", "sms_change", "sms_change_password", "sms_recover",
            "email_login", "email_bind", "email_change", "email_change_password", "email_recover");
    private static final Set<String> BUSINESS_SET = Set.copyOf(BUSINESSES);
    private static final String DEFAULT_SMS_BODY =
            "您的验证码为：{{code}}，{{expireMinutes}} 分钟内有效。";
    private static final String DEFAULT_EMAIL_SUBJECT = "【BrainID】验证码通知";
    private static final String DEFAULT_EMAIL_BODY = "<p>您好，</p>"
            + "<p>您的验证码为：<strong>{{code}}</strong>，{{expireMinutes}} 分钟内有效。</p>"
            + "<p>如非本人操作，请忽略此邮件。</p>";

    private final VerificationTemplateMapper mapper;
    private final AuditRecorder audit;

    public VerificationTemplateService(VerificationTemplateMapper mapper, AuditRecorder audit) {
        this.mapper = mapper;
        this.audit = audit;
    }

    public List<VerificationTemplateView> get() {
        return BUSINESSES.stream()
                .map(business -> {
                    VerificationTemplateEntity entity = mapper.selectById(business);
                    return entity == null ? defaults(business)
                            : new VerificationTemplateView(
                                    business,
                                    entity.getSubject() == null ? "" : entity.getSubject(),
                                    entity.getBody());
                })
                .toList();
    }

    public VerificationTemplateView update(String business, VerificationTemplateUpdateRequest request) {
        String key = business == null ? "" : business.strip().toLowerCase();
        if (!BUSINESS_SET.contains(key)) {
            throw invalid("business is not supported");
        }
        String body = request.body() == null ? "" : request.body().strip();
        if (body.isEmpty() || body.length() > 100_000) {
            throw invalid("body must be between 1 and 100000 characters");
        }
        String subject = request.subject() == null ? "" : request.subject().strip();
        if (subject.length() > 500) {
            throw invalid("subject must not exceed 500 characters");
        }
        boolean email = key.startsWith("email_");
        if (email && subject.isEmpty()) {
            throw invalid("subject is required for email templates");
        }
        VerificationTemplateEntity entity = mapper.selectById(key);
        if (entity == null) {
            entity = new VerificationTemplateEntity();
            entity.setBusiness(key);
        }
        entity.setSubject(email ? subject : "");
        entity.setBody(body);
        if (entity.getVersion() == null) {
            mapper.insert(entity);
        } else if (mapper.updateById(entity) != 1) {
            throw new IllegalStateException("verification template was modified concurrently");
        }
        audit.record("VERIFICATION_TEMPLATE_UPDATED", AuditOutcome.SUCCESS, "verification",
                key, Map.of("business", key));
        return new VerificationTemplateView(key, email ? subject : "", body);
    }

    private static VerificationTemplateView defaults(String business) {
        return business.startsWith("email_")
                ? new VerificationTemplateView(business, DEFAULT_EMAIL_SUBJECT, DEFAULT_EMAIL_BODY)
                : new VerificationTemplateView(business, "", DEFAULT_SMS_BODY);
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }
}