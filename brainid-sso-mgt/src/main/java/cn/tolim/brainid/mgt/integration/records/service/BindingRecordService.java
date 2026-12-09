package cn.tolim.brainid.mgt.integration.records.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.regex.Pattern;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.core.page.PageResult;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.mgt.integration.records.persistence.IntegrationRecordsMapper;
import cn.tolim.brainid.mgt.integration.records.web.BindingRecordItem;

public class BindingRecordService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int EXPORT_LIMIT = 10_000;
    private static final Pattern PROVIDER = Pattern.compile("[a-z][a-z0-9_]{0,31}");

    private final IntegrationRecordsMapper mapper;

    public BindingRecordService(IntegrationRecordsMapper mapper) {
        this.mapper = mapper;
    }

    public PageResult<BindingRecordItem> search(
            String provider,
            String keyword,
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
        String providerFilter = providerFilter(provider);
        String needle = keywordPattern(keyword);
        Instant fromInstant = fromInstant(from);
        Instant toInstant = toInstant(to);
        requireValidRange(from, to);
        long total = mapper.countBindings(providerFilter, needle, fromInstant, toInstant);
        List<BindingRecordItem> items = mapper.findBindings(
                        providerFilter, needle, fromInstant, toInstant, size, (page - 1) * size)
                .stream()
                .map(row -> new BindingRecordItem(
                        Long.toString(row.getId()),
                        Long.toString(row.getAccountId()),
                        row.getLoginName(),
                        row.getDisplayName(),
                        row.getProvider(),
                        row.getExternalId(),
                        row.getCreatedAt(),
                        row.getUpdatedAt()))
                .toList();
        return new PageResult<>(items, page, size, total);
    }

    public String exportCsv(String provider, String keyword, LocalDate from, LocalDate to) {
        requireValidRange(from, to);
        List<BindingRecordItem> items = mapper.findBindings(
                        providerFilter(provider), keywordPattern(keyword),
                        fromInstant(from), toInstant(to), EXPORT_LIMIT, 0)
                .stream()
                .map(row -> new BindingRecordItem(
                        Long.toString(row.getId()),
                        Long.toString(row.getAccountId()),
                        row.getLoginName(),
                        row.getDisplayName(),
                        row.getProvider(),
                        row.getExternalId(),
                        row.getCreatedAt(),
                        row.getUpdatedAt()))
                .toList();
        StringBuilder csv = new StringBuilder(
                "id,account_id,login_name,display_name,provider,external_id,bound_at,updated_at\n");
        for (BindingRecordItem item : items) {
            csv.append(cell(item.id()))
                    .append(',').append(cell(item.accountId()))
                    .append(',').append(cell(item.loginName()))
                    .append(',').append(cell(item.displayName()))
                    .append(',').append(cell(item.provider()))
                    .append(',').append(cell(item.externalId()))
                    .append(',').append(cell(item.boundAt() == null ? null : item.boundAt().toString()))
                    .append(',').append(cell(item.updatedAt() == null ? null : item.updatedAt().toString()))
                    .append('\n');
        }
        return csv.toString();
    }

    private static String providerFilter(String provider) {
        String value = text(provider);
        if (value == null) {
            return null;
        }
        if (!PROVIDER.matcher(value).matches()) {
            throw invalid("provider must match " + PROVIDER.pattern());
        }
        return value;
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

    static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }
}