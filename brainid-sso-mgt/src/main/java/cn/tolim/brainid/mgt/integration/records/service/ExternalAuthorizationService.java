package cn.tolim.brainid.mgt.integration.records.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import cn.tolim.brainid.communal.core.page.PageResult;
import cn.tolim.brainid.mgt.integration.records.persistence.IntegrationRecordsMapper;
import cn.tolim.brainid.mgt.integration.records.web.ExternalAuthorizationItem;

public class ExternalAuthorizationService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int EXPORT_LIMIT = 10_000;
    private static final Pattern PROVIDER = Pattern.compile("[a-z][a-z0-9_]{0,31}");

    private final IntegrationRecordsMapper mapper;

    public ExternalAuthorizationService(IntegrationRecordsMapper mapper) {
        this.mapper = mapper;
    }

    public PageResult<ExternalAuthorizationItem> search(
            String provider,
            String outcome,
            String keyword,
            LocalDate from,
            LocalDate to,
            int page,
            int size) {
        if (page < 1) {
            throw BindingRecordService.invalid("page must be at least 1");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw BindingRecordService.invalid("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        String providerFilter = providerFilter(provider);
        String outcomeFilter = outcomeFilter(outcome);
        String needle = keywordPattern(keyword);
        Instant fromInstant = fromInstant(from);
        Instant toInstant = toInstant(to);
        requireValidRange(from, to);
        long total = mapper.countAuthorizations(providerFilter, outcomeFilter, needle, fromInstant, toInstant);
        List<ExternalAuthorizationItem> items = mapper.findAuthorizations(
                        providerFilter, outcomeFilter, needle, fromInstant, toInstant,
                        size, (page - 1) * size)
                .stream()
                .map(ExternalAuthorizationService::toItem)
                .toList();
        return new PageResult<>(items, page, size, total);
    }

    public String exportCsv(
            String provider, String outcome, String keyword, LocalDate from, LocalDate to) {
        requireValidRange(from, to);
        List<ExternalAuthorizationItem> items = mapper.findAuthorizations(
                        providerFilter(provider), outcomeFilter(outcome), keywordPattern(keyword),
                        fromInstant(from), toInstant(to), EXPORT_LIMIT, 0)
                .stream()
                .map(ExternalAuthorizationService::toItem)
                .toList();
        StringBuilder csv = new StringBuilder(
                "id,occurred_at,account_id,account_name,provider,outcome,reason,client_ip\n");
        for (ExternalAuthorizationItem item : items) {
            csv.append(cell(item.id()))
                    .append(',').append(cell(item.occurredAt() == null ? null : item.occurredAt().toString()))
                    .append(',').append(cell(item.accountId()))
                    .append(',').append(cell(item.accountName()))
                    .append(',').append(cell(item.provider()))
                    .append(',').append(cell(item.outcome()))
                    .append(',').append(cell(item.reason()))
                    .append(',').append(cell(item.clientIp()))
                    .append('\n');
        }
        return csv.toString();
    }

    private static ExternalAuthorizationItem toItem(
            cn.tolim.brainid.mgt.integration.records.persistence.ExternalAuthorizationRow row) {
        boolean accountTarget = "account".equals(row.getTargetType());
        String accountName = row.getDisplayName() == null ? row.getLoginName() : row.getDisplayName();
        return new ExternalAuthorizationItem(
                Long.toString(row.getId()),
                row.getOccurredAt(),
                accountTarget ? row.getTargetId() : null,
                accountTarget ? accountName : null,
                row.getProvider(),
                row.getOutcome(),
                row.getReason(),
                row.getClientIp());
    }

    private static String providerFilter(String provider) {
        String value = text(provider);
        if (value == null) {
            return null;
        }
        if (!PROVIDER.matcher(value).matches()) {
            throw BindingRecordService.invalid("provider must match " + PROVIDER.pattern());
        }
        return value;
    }

    private static String outcomeFilter(String outcome) {
        String value = text(outcome);
        if (value == null) {
            return null;
        }
        String normalized = value.toUpperCase(Locale.ROOT);
        if (!normalized.equals("SUCCESS") && !normalized.equals("FAILURE")) {
            throw BindingRecordService.invalid("outcome must be one of success, failure");
        }
        return normalized;
    }

    private static String keywordPattern(String keyword) {
        String value = text(keyword);
        if (value == null) {
            return null;
        }
        if (value.length() > 100) {
            throw BindingRecordService.invalid("keyword must not exceed 100 characters");
        }
        return "%" + value + "%";
    }

    private static void requireValidRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw BindingRecordService.invalid("from must not be after to");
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
}