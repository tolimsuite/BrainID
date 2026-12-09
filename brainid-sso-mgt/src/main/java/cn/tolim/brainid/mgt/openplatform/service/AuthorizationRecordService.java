package cn.tolim.brainid.mgt.openplatform.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.core.page.PageResult;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.mgt.openplatform.persistence.AuthorizationAdminMapper;
import cn.tolim.brainid.mgt.openplatform.persistence.AuthorizationRow;
import cn.tolim.brainid.mgt.openplatform.web.AuthorizationRecordItem;

public class AuthorizationRecordService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int EXPORT_LIMIT = 10_000;
    private static final int MAX_REVOKE_IDS = 100;
    private static final Set<String> GRANT_TYPES = Set.of(
            "authorization_code",
            "client_credentials",
            "refresh_token",
            "urn:ietf:params:oauth:grant-type:device_code",
            "device_code");

    private final AuthorizationAdminMapper mapper;
    private final AuditRecorder audit;
    private final Clock clock;

    public AuthorizationRecordService(AuthorizationAdminMapper mapper, AuditRecorder audit, Clock clock) {
        this.mapper = mapper;
        this.audit = audit;
        this.clock = clock;
    }

    public PageResult<AuthorizationRecordItem> search(
            String applicationId,
            String keyword,
            String grantType,
            LocalDate from,
            LocalDate to,
            int page,
            int size) {
        if (page < 1) {
            throw invalid("page must be at least 1");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw invalid("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        String application = applicationFilter(applicationId);
        String needle = keywordPattern(keyword);
        String grant = grantTypeFilter(grantType);
        Instant fromInstant = fromInstant(from);
        Instant toInstant = toInstant(to);
        requireValidRange(from, to);
        long total = mapper.count(application, needle, grant, fromInstant, toInstant);
        List<AuthorizationRecordItem> items = mapper.search(
                        application, needle, grant, fromInstant, toInstant, size, (page - 1) * size)
                .stream()
                .map(this::toItem)
                .toList();
        return new PageResult<>(items, page, size, total);
    }

    public int revoke(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            throw invalid("ids must not be empty");
        }
        if (ids.size() > MAX_REVOKE_IDS) {
            throw invalid("ids must not exceed " + MAX_REVOKE_IDS);
        }
        List<String> clean = ids.stream()
                .filter(id -> id != null && !id.isBlank() && id.length() <= 100)
                .distinct()
                .toList();
        if (clean.isEmpty()) {
            throw invalid("ids must contain valid authorization identifiers");
        }
        int deleted = mapper.deleteByIds(clean);
        audit.record("AUTHORIZATION_REVOKED", AuditOutcome.SUCCESS, "authorization", null,
                Map.of("count", deleted));
        return deleted;
    }

    public String exportCsv(
            String applicationId,
            String keyword,
            String grantType,
            LocalDate from,
            LocalDate to) {
        requireValidRange(from, to);
        List<AuthorizationRecordItem> items = mapper.search(
                        applicationFilter(applicationId),
                        keywordPattern(keyword),
                        grantTypeFilter(grantType),
                        fromInstant(from),
                        toInstant(to),
                        EXPORT_LIMIT,
                        0)
                .stream()
                .map(this::toItem)
                .toList();
        StringBuilder csv = new StringBuilder(String.join(",",
                "id", "application_id", "application_name", "client_code", "principal_id",
                "principal_name", "grant_type", "scopes", "access_token_type", "issued_at",
                "access_expires_at", "refresh_expires_at", "status")).append('\n');
        for (AuthorizationRecordItem item : items) {
            csv.append(cell(item.id()))
                    .append(',').append(cell(item.applicationId()))
                    .append(',').append(cell(item.applicationName()))
                    .append(',').append(cell(item.clientCode()))
                    .append(',').append(cell(item.principalId()))
                    .append(',').append(cell(item.principalName()))
                    .append(',').append(cell(item.grantType()))
                    .append(',').append(cell(String.join(" ", item.scopes())))
                    .append(',').append(cell(item.accessTokenType()))
                    .append(',').append(cell(item.issuedAt() == null ? null : item.issuedAt().toString()))
                    .append(',').append(cell(item.accessExpiresAt() == null ? null : item.accessExpiresAt().toString()))
                    .append(',').append(cell(item.refreshExpiresAt() == null ? null : item.refreshExpiresAt().toString()))
                    .append(',').append(cell(item.status()))
                    .append('\n');
        }
        return csv.toString();
    }

    private AuthorizationRecordItem toItem(AuthorizationRow row) {
        Instant now = clock.instant();
        boolean active = (row.getAccessTokenExpiresAt() != null && row.getAccessTokenExpiresAt().isAfter(now))
                || (row.getRefreshTokenExpiresAt() != null && row.getRefreshTokenExpiresAt().isAfter(now));
        return new AuthorizationRecordItem(
                row.getId(),
                row.getApplicationId() == null ? row.getClientCode() : Long.toString(row.getApplicationId()),
                row.getApplicationName(),
                row.getClientCode(),
                row.getPrincipalName(),
                row.getPrincipalDisplayName() == null ? row.getPrincipalName() : row.getPrincipalDisplayName(),
                row.getAuthorizationGrantType(),
                scopes(row.getAuthorizedScopes()),
                row.getAccessTokenType(),
                row.getAccessTokenIssuedAt() == null ? row.getAuthorizationCodeIssuedAt() : row.getAccessTokenIssuedAt(),
                row.getAccessTokenExpiresAt(),
                row.getRefreshTokenExpiresAt(),
                active ? "active" : "expired");
    }

    private static List<String> scopes(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::strip)
                .filter(scope -> !scope.isEmpty())
                .toList();
    }

    private static String applicationFilter(String applicationId) {
        String value = text(applicationId);
        if (value == null) {
            return null;
        }
        try {
            return Long.toString(Long.parseLong(value));
        } catch (NumberFormatException e) {
            throw invalid("applicationId must be numeric");
        }
    }

    private static String keywordPattern(String keyword) {
        String value = text(keyword);
        if (value == null) {
            return null;
        }
        if (value.length() > 100) {
            throw invalid("keyword must not exceed 100 characters");
        }
        return "%" + value + "%";
    }

    private static String grantTypeFilter(String grantType) {
        String value = text(grantType);
        if (value == null) {
            return null;
        }
        String normalized = value.toLowerCase(Locale.ROOT);
        if (!GRANT_TYPES.contains(normalized)) {
            throw invalid("grantType is not supported");
        }
        return normalized;
    }

    private static void requireValidRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw invalid("from must not be after to");
        }
    }

    private static Instant fromInstant(LocalDate from) {
        return from == null ? null : from.atStartOfDay(ZoneId.systemDefault()).toInstant();
    }

    private static Instant toInstant(LocalDate to) {
        return to == null ? null : to.atTime(LocalTime.MAX).atZone(ZoneId.systemDefault()).toInstant();
    }

    private static String text(String value) {
        return value == null || value.isBlank() ? null : value.strip();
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