package cn.tolim.brainid.mgt.verification.service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.core.page.PageResult;
import cn.tolim.brainid.communal.core.text.Texts;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.mgt.verification.persistence.VerificationRecordEntity;
import cn.tolim.brainid.mgt.verification.persistence.VerificationRecordMapper;
import cn.tolim.brainid.mgt.verification.web.VerificationRecordItem;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

public class VerificationRecordService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int EXPORT_LIMIT = 10_000;
    private static final int MAX_DELETE_IDS = 100;
    private static final Set<String> CHANNELS = Set.of("sms", "email");
    private static final Set<String> STATUSES = Set.of("sent", "verified", "failed");
    private static final Set<String> BUSINESSES = Set.of(
            "sms_login", "sms_bind", "sms_change", "sms_change_password", "sms_recover",
            "email_login", "email_bind", "email_change", "email_change_password", "email_recover");
    private static final Set<String> SORTS = Set.of("recent", "verified", "attempts");

    private final VerificationRecordMapper mapper;
    private final CryptoFacade crypto;
    private final AuditRecorder audit;

    public VerificationRecordService(
            VerificationRecordMapper mapper, CryptoFacade crypto, AuditRecorder audit) {
        this.mapper = mapper;
        this.crypto = crypto;
        this.audit = audit;
    }

    public PageResult<VerificationRecordItem> search(
            String id, String requestIp, String recipient, String code,
            String channel, String status, String business, String sort,
            int page, int size) {
        if (page < 1) {
            throw invalid("page must be at least 1");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw invalid("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        String sortValue = enumValue("sort", sort, SORTS, "recent");
        long total = mapper.selectCount(filter(id, requestIp, recipient, code, channel, status, business));
        LambdaQueryWrapper<VerificationRecordEntity> wrapper =
                filter(id, requestIp, recipient, code, channel, status, business);
        switch (sortValue) {
            case "verified" -> wrapper.orderByDesc(VerificationRecordEntity::getVerifiedAt);
            case "attempts" -> wrapper.orderByDesc(VerificationRecordEntity::getAttempts);
            default -> wrapper.orderByDesc(
                    VerificationRecordEntity::getSentAt, VerificationRecordEntity::getId);
        }
        wrapper.last("limit " + size + " offset " + (page - 1) * size);
        List<VerificationRecordItem> items = mapper.selectList(wrapper).stream()
                .map(this::toItem)
                .toList();
        return new PageResult<>(items, page, size, total);
    }

    public int delete(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            throw invalid("ids must not be empty");
        }
        if (ids.size() > MAX_DELETE_IDS) {
            throw invalid("ids must not exceed " + MAX_DELETE_IDS);
        }
        List<Long> parsed = ids.stream().map(VerificationRecordService::parseId).distinct().toList();
        int deleted = mapper.deleteByIds(parsed);
        audit.record("VERIFICATION_RECORDS_DELETED", AuditOutcome.SUCCESS, "verification", "records",
                Map.of("count", deleted));
        return deleted;
    }

    public String exportCsv(
            String id, String requestIp, String recipient, String code,
            String channel, String status, String business, String sort) {
        String sortValue = enumValue("sort", sort, SORTS, "recent");
        LambdaQueryWrapper<VerificationRecordEntity> wrapper =
                filter(id, requestIp, recipient, code, channel, status, business);
        switch (sortValue) {
            case "verified" -> wrapper.orderByDesc(VerificationRecordEntity::getVerifiedAt);
            case "attempts" -> wrapper.orderByDesc(VerificationRecordEntity::getAttempts);
            default -> wrapper.orderByDesc(
                    VerificationRecordEntity::getSentAt, VerificationRecordEntity::getId);
        }
        wrapper.last("limit " + EXPORT_LIMIT);
        StringBuilder csv = new StringBuilder(String.join(",",
                "id", "request_ip", "channel", "send_provider", "business", "recipient", "code",
                "message", "status", "attempts", "sent_at", "verified_at")).append('\n');
        for (VerificationRecordEntity row : mapper.selectList(wrapper)) {
            csv.append(cell(Long.toString(row.getId())))
                    .append(',').append(cell(row.getRequestIp()))
                    .append(',').append(cell(row.getChannel()))
                    .append(',').append(cell(row.getSendProvider()))
                    .append(',').append(cell(row.getBusiness()))
                    .append(',').append(cell(row.getRecipient()))
                    .append(',').append(cell(decrypt(row.getCodeSealed())))
                    .append(',').append(cell(row.getMessage()))
                    .append(',').append(cell(row.getStatus()))
                    .append(',').append(row.getAttempts())
                    .append(',').append(cell(row.getSentAt() == null ? null : row.getSentAt().toString()))
                    .append(',').append(cell(row.getVerifiedAt() == null ? null : row.getVerifiedAt().toString()))
                    .append('\n');
        }
        return csv.toString();
    }

    private LambdaQueryWrapper<VerificationRecordEntity> filter(
            String id, String requestIp, String recipient, String code,
            String channel, String status, String business) {
        LambdaQueryWrapper<VerificationRecordEntity> wrapper = Wrappers.lambdaQuery();
        if (Texts.blankToNull(id) != null) {
            wrapper.eq(VerificationRecordEntity::getId, parseId(id));
        }
        if (Texts.blankToNull(requestIp) != null) {
            wrapper.eq(VerificationRecordEntity::getRequestIp, Texts.blankToNull(requestIp));
        }
        if (Texts.blankToNull(recipient) != null) {
            wrapper.like(VerificationRecordEntity::getRecipient, Texts.blankToNull(recipient));
        }
        if (Texts.blankToNull(code) != null) {
            wrapper.eq(VerificationRecordEntity::getCodeDigest, crypto.digests().sha256Hex(Texts.blankToNull(code)));
        }
        String channelValue = Texts.blankToNull(channel);
        if (channelValue != null) {
            wrapper.eq(VerificationRecordEntity::getChannel, enumValue("channel", channelValue, CHANNELS, null));
        }
        String statusValue = Texts.blankToNull(status);
        if (statusValue != null) {
            wrapper.eq(VerificationRecordEntity::getStatus, enumValue("status", statusValue, STATUSES, null));
        }
        String businessValue = Texts.blankToNull(business);
        if (businessValue != null) {
            wrapper.eq(VerificationRecordEntity::getBusiness,
                    enumValue("business", businessValue, BUSINESSES, null));
        }
        return wrapper;
    }

    private VerificationRecordItem toItem(VerificationRecordEntity row) {
        return new VerificationRecordItem(
                Long.toString(row.getId()),
                row.getSentAt(),
                row.getChannel(),
                row.getSendProvider(),
                row.getBusiness(),
                row.getRecipient(),
                decrypt(row.getCodeSealed()),
                row.getMessage(),
                row.getStatus(),
                row.getAttempts(),
                row.getVerifiedAt(),
                row.getRequestIp());
    }

    private String decrypt(String sealed) {
        if (sealed == null || sealed.isBlank()) {
            return "—";
        }
        try {
            return crypto.open(sealed);
        } catch (RuntimeException e) {
            return "—";
        }
    }

    private static Long parseId(String value) {
        String text = Texts.blankToNull(value);
        if (text == null) {
            throw invalid("id must not be blank");
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            throw invalid("id must be numeric");
        }
    }

    private static String enumValue(String field, String value, Set<String> supported, String fallback) {
        String normalized = value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty() && fallback != null) {
            return fallback;
        }
        if (!supported.contains(normalized)) {
            throw invalid(field + " is not supported");
        }
        return normalized;
    }

    private static String cell(String value) {
        String text = value == null ? "" : value;
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return '"' + text.replace("\"", "\"\"") + '"';
        }
        return text;
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }
}