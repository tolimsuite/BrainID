package cn.tolim.brainid.mgt.log.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.core.page.PageResult;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.mgt.log.persistence.SyncLogEntity;
import cn.tolim.brainid.mgt.log.persistence.SyncLogMapper;
import cn.tolim.brainid.mgt.log.web.SyncLogItem;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

public class SyncLogService {

    private static final int EXPORT_LIMIT = 10_000;
    private static final int MAX_PAGE_SIZE = 100;
    private static final List<String> STATUSES = List.of("success", "failure");

    private final SyncLogMapper mapper;
    private final Clock clock;

    public SyncLogService(SyncLogMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.clock = clock;
    }

    public void record(String provider, String triggerType, boolean success, long durationMs, String message) {
        SyncLogEntity entity = new SyncLogEntity();
        entity.setOccurredAt(clock.instant());
        entity.setProvider(provider);
        entity.setTriggerType(triggerType);
        entity.setStatus(success ? "success" : "failure");
        entity.setDurationMs(durationMs);
        entity.setMessage(message);
        mapper.insert(entity);
    }

    public PageResult<SyncLogItem> search(
            String provider,
            String status,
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
        long total = mapper.selectCount(filter(provider, status, from, to));
        LambdaQueryWrapper<SyncLogEntity> wrapper = filter(provider, status, from, to)
                .orderByDesc(SyncLogEntity::getOccurredAt, SyncLogEntity::getId)
                .last("limit " + size + " offset " + (page - 1) * size);
        return new PageResult<>(mapper.selectList(wrapper).stream()
                .map(SyncLogService::toItem)
                .toList(), page, size, total);
    }

    public String exportCsv(String provider, String status, LocalDate from, LocalDate to) {
        List<SyncLogEntity> rows = mapper.selectList(filter(provider, status, from, to)
                .orderByDesc(SyncLogEntity::getOccurredAt, SyncLogEntity::getId)
                .last("limit " + EXPORT_LIMIT));
        StringBuilder csv = new StringBuilder(
                "occurred_at,provider,trigger,status,scanned,provisioned,skipped,failed,duration_ms,message\n");
        for (SyncLogEntity row : rows) {
            csv.append(cell(row.getOccurredAt().toString()))
                    .append(',').append(cell(row.getProvider()))
                    .append(',').append(cell(row.getTriggerType()))
                    .append(',').append(cell(row.getStatus()))
                    .append(',').append(row.getScanned())
                    .append(',').append(row.getProvisioned())
                    .append(',').append(row.getSkipped())
                    .append(',').append(row.getFailed())
                    .append(',').append(row.getDurationMs())
                    .append(',').append(cell(row.getMessage()))
                    .append('\n');
        }
        return csv.toString();
    }

    private static LambdaQueryWrapper<SyncLogEntity> filter(
            String provider, String status, LocalDate from, LocalDate to) {
        LambdaQueryWrapper<SyncLogEntity> wrapper = Wrappers.lambdaQuery();
        String providerText = text(provider);
        if (providerText != null) {
            wrapper.eq(SyncLogEntity::getProvider, providerText.toLowerCase(Locale.ROOT));
        }
        String statusText = text(status);
        if (statusText != null) {
            if (!STATUSES.contains(statusText.toLowerCase(Locale.ROOT))) {
                throw invalid("status must be one of success, failure");
            }
            wrapper.eq(SyncLogEntity::getStatus, statusText.toLowerCase(Locale.ROOT));
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw invalid("from must not be after to");
        }
        ZoneId zone = ZoneId.systemDefault();
        if (from != null) {
            wrapper.ge(SyncLogEntity::getOccurredAt, from.atStartOfDay(zone).toInstant());
        }
        if (to != null) {
            wrapper.le(SyncLogEntity::getOccurredAt, to.atTime(LocalTime.MAX).atZone(zone).toInstant());
        }
        return wrapper;
    }

    private static SyncLogItem toItem(SyncLogEntity entity) {
        return new SyncLogItem(
                entity.getId(),
                entity.getOccurredAt(),
                entity.getProvider(),
                entity.getTriggerType(),
                entity.getStatus(),
                entity.getScanned(),
                entity.getProvisioned(),
                entity.getSkipped(),
                entity.getFailed(),
                entity.getDurationMs(),
                entity.getMessage());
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