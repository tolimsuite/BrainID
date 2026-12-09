package cn.tolim.brainid.mgt.monitor.service;

import java.io.IOException;
import java.io.Writer;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cn.tolim.brainid.communal.core.page.PageQuery;
import cn.tolim.brainid.communal.core.page.PageResult;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.data.pagination.Pagination;
import cn.tolim.brainid.mgt.monitor.persistence.ApiRequestLogEntity;
import cn.tolim.brainid.mgt.monitor.persistence.ApiRequestLogMapper;
import cn.tolim.brainid.mgt.monitor.persistence.ApiRequestLogMapper.DurationBucketsRow;
import cn.tolim.brainid.mgt.monitor.persistence.ApiRequestLogMapper.GeoSummaryRow;
import cn.tolim.brainid.mgt.monitor.persistence.ApiRequestLogMapper.RangeSummaryRow;
import cn.tolim.brainid.mgt.monitor.persistence.ApiRequestLogMapper.RegionCountRow;
import cn.tolim.brainid.mgt.monitor.persistence.ApiRequestLogMapper.TrendRow;
import cn.tolim.brainid.mgt.monitor.web.ApiRequestCountryCount;
import cn.tolim.brainid.mgt.monitor.web.ApiRequestDurationBucket;
import cn.tolim.brainid.mgt.monitor.web.ApiRequestLogQuery;
import cn.tolim.brainid.mgt.monitor.web.ApiRequestLogItem;
import cn.tolim.brainid.mgt.monitor.web.ApiRequestOverviewResponse;
import cn.tolim.brainid.mgt.monitor.web.ApiRequestPathCount;
import cn.tolim.brainid.mgt.monitor.web.ApiRequestProvinceCount;
import cn.tolim.brainid.mgt.monitor.web.ApiRequestTrendPoint;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

public final class ApiRequestLogService {

    private static final int TOP_PATH_LIMIT = 10;
    private static final int EXPORT_LIMIT = 10_000;
    private static final String CSV_HEADER = String.join(",",
            "request_id", "occurred_at", "method", "path", "status", "duration_ms",
            "user_id", "admin_id", "client_ip", "country", "province", "city", "isp",
            "request_body", "response_body");

    private final ApiRequestLogMapper mapper;
    private final CryptoFacade crypto;
    private final Clock clock;

    public ApiRequestLogService(ApiRequestLogMapper mapper, CryptoFacade crypto, Clock clock) {
        this.mapper = mapper;
        this.crypto = crypto;
        this.clock = clock;
    }

    public ApiRequestOverviewResponse overview(String range) {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.ofInstant(clock.instant(), zone);
        Instant todayStart = today.atStartOfDay(zone).toInstant();
        Instant monthStart = today.withDayOfMonth(1).atStartOfDay(zone).toInstant();
        Instant from = rangeStart(range, today, zone);

        RangeSummaryRow summary = mapper.rangeSummary(from);
        GeoSummaryRow geo = mapper.geoSummary(from);
        long totalDurationSeconds = Math.round(summary.durationMillis() / 1000.0);
        long averageDurationMillis = summary.total() == 0
                ? 0
                : Math.round((double) summary.durationMillis() / summary.total());

        List<ApiRequestProvinceCount> provinces = mapper.provinceRanking(from).stream()
                .map(row -> new ApiRequestProvinceCount(row.name(), row.total()))
                .toList();
        List<ApiRequestCountryCount> countries = mapper.countryRanking(from).stream()
                .map(row -> new ApiRequestCountryCount(row.name(), row.total()))
                .toList();
        List<ApiRequestPathCount> topPaths = mapper.topPaths(from, TOP_PATH_LIMIT).stream()
                .map(row -> new ApiRequestPathCount(row.path(), row.total()))
                .toList();
        DurationBucketsRow buckets = mapper.durationBuckets(from);
        List<ApiRequestDurationBucket> durationBuckets = List.of(
                new ApiRequestDurationBucket("lt100", buckets.lt100()),
                new ApiRequestDurationBucket("100to500", buckets.b100To500()),
                new ApiRequestDurationBucket("500to1000", buckets.b500To1000()),
                new ApiRequestDurationBucket("gte1000", buckets.gte1000()));

        String granularity = granularity(range);
        List<ApiRequestTrendPoint> trend = trend(range, granularity, today, from, zone);

        return new ApiRequestOverviewResponse(
                mapper.countSince(todayStart),
                mapper.countSince(monthStart),
                mapper.countSince(null),
                totalDurationSeconds,
                averageDurationMillis,
                summary.slow(),
                geo.located(),
                geo.unlocated(),
                geo.overseas(),
                granularity,
                provinces,
                countries,
                trend,
                topPaths,
                durationBuckets);
    }

    public PageResult<ApiRequestLogItem> search(ApiRequestLogQuery filter, String sort, PageQuery query) {
        Page<ApiRequestLogEntity> page = Pagination.toPage(query);
        Page<ApiRequestLogEntity> result = mapper.selectPage(page, applySort(filterWrapper(filter), sort));
        List<ApiRequestLogItem> items = result.getRecords().stream()
                .map(ApiRequestLogService::toItem)
                .toList();
        return PageResult.of(items, query, result.getTotal());
    }

    public long deleteByIds(List<Long> ids) {
        return mapper.deleteByIds(ids);
    }

    public long deleteRange(ApiRequestLogQuery filter) {
        return mapper.delete(filterWrapper(filter));
    }

    public void writeCsv(ApiRequestLogQuery filter, Writer writer) throws IOException {
        Page<ApiRequestLogEntity> page = new Page<>(1, EXPORT_LIMIT);
        page.setSearchCount(false);
        List<ApiRequestLogEntity> rows = mapper.selectPage(page, applySort(filterWrapper(filter), "time"))
                .getRecords();
        writer.write('\uFEFF');
        writer.write(CSV_HEADER);
        writer.write('\n');
        for (ApiRequestLogEntity row : rows) {
            writer.write(String.join(",",
                    csv(row.getId()),
                    csv(row.getOccurredAt()),
                    csv(row.getMethod()),
                    csv(row.getPath()),
                    csv(row.getStatus()),
                    csv(row.getDurationMs()),
                    csv(row.getUserId()),
                    csv(row.getAdminId()),
                    csv(row.getClientIp()),
                    csv(row.getCountry()),
                    csv(row.getProvince()),
                    csv(row.getCity()),
                    csv(row.getIsp()),
                    csv(row.getRequestBody()),
                    csv(row.getResponseBody())));
            writer.write('\n');
        }
        writer.flush();
    }

    private LambdaQueryWrapper<ApiRequestLogEntity> filterWrapper(ApiRequestLogQuery filter) {
        LambdaQueryWrapper<ApiRequestLogEntity> wrapper = Wrappers.lambdaQuery();
        if (filter.requestId() != null) {
            wrapper.eq(ApiRequestLogEntity::getId, filter.requestId());
        }
        String ip = text(filter.ip());
        if (ip != null) {
            wrapper.eq(ApiRequestLogEntity::getClientIp, ip);
        }
        String path = text(filter.path());
        if (path != null) {
            wrapper.like(ApiRequestLogEntity::getPath, path);
        }
        String token = text(filter.token());
        if (token != null) {
            wrapper.eq(ApiRequestLogEntity::getTokenFingerprint, crypto.digests().sha256Hex(token));
        }
        String userId = text(filter.userId());
        if (userId != null) {
            wrapper.eq(ApiRequestLogEntity::getUserId, userId);
        }
        String adminId = text(filter.adminId());
        if (adminId != null) {
            wrapper.eq(ApiRequestLogEntity::getAdminId, adminId);
        }
        if (filter.status() != null) {
            wrapper.eq(ApiRequestLogEntity::getStatus, filter.status());
        }
        if (filter.statusMin() != null) {
            wrapper.ge(ApiRequestLogEntity::getStatus, filter.statusMin());
        }
        if (filter.statusMax() != null) {
            wrapper.le(ApiRequestLogEntity::getStatus, filter.statusMax());
        }
        ZoneId zone = ZoneId.systemDefault();
        if (filter.from() != null) {
            wrapper.ge(ApiRequestLogEntity::getOccurredAt, filter.from().atStartOfDay(zone).toInstant());
        }
        if (filter.to() != null) {
            wrapper.lt(ApiRequestLogEntity::getOccurredAt,
                    filter.to().plusDays(1).atStartOfDay(zone).toInstant());
        }
        return wrapper;
    }

    private static LambdaQueryWrapper<ApiRequestLogEntity> applySort(
            LambdaQueryWrapper<ApiRequestLogEntity> wrapper, String sort) {
        return switch (sort) {
            case "time" -> wrapper.orderByDesc(
                    ApiRequestLogEntity::getOccurredAt, ApiRequestLogEntity::getId);
            case "duration" -> wrapper.orderByDesc(
                    ApiRequestLogEntity::getDurationMs, ApiRequestLogEntity::getId);
            default -> wrapper.orderByDesc(ApiRequestLogEntity::getId);
        };
    }

    private static ApiRequestLogItem toItem(ApiRequestLogEntity entity) {
        return new ApiRequestLogItem(
                entity.getId(),
                entity.getOccurredAt(),
                entity.getMethod(),
                entity.getPath(),
                entity.getRequestBody(),
                entity.getStatus(),
                entity.getResponseBody(),
                entity.getDurationMs(),
                entity.getUserId(),
                entity.getAdminId(),
                entity.getClientIp(),
                entity.getCountry(),
                entity.getProvince(),
                entity.getCity(),
                entity.getIsp());
    }

    private static String csv(Object value) {
        if (value == null) {
            return "\"\"";
        }
        String text = String.valueOf(value);
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

    private static String text(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private Instant rangeStart(String range, LocalDate today, ZoneId zone) {
        return switch (range) {
            case "today" -> today.atStartOfDay(zone).toInstant();
            case "7d" -> today.minusDays(6).atStartOfDay(zone).toInstant();
            case "30d" -> today.minusDays(29).atStartOfDay(zone).toInstant();
            case "1y" -> today.minusMonths(11).withDayOfMonth(1).atStartOfDay(zone).toInstant();
            case "all" -> null;
            default -> throw new IllegalArgumentException("unsupported range: " + range);
        };
    }

    private static String granularity(String range) {
        return switch (range) {
            case "today" -> "hour";
            case "1y", "all" -> "month";
            default -> "day";
        };
    }

    private List<ApiRequestTrendPoint> trend(
            String range, String granularity, LocalDate today, Instant from, ZoneId zone) {
        return switch (granularity) {
            case "hour" -> hourlyTrend(today, from, zone);
            case "month" -> monthlyTrend(range, today, from, zone);
            default -> dailyTrend(range, today, from, zone);
        };
    }

    private List<ApiRequestTrendPoint> hourlyTrend(LocalDate today, Instant from, ZoneId zone) {
        Map<LocalDateTime, Long> recorded = new HashMap<>();
        for (TrendRow row : mapper.hourlyTrend(from, zone.getId())) {
            recorded.put(row.bucket(), row.total());
        }
        List<ApiRequestTrendPoint> trend = new ArrayList<>();
        LocalDateTime start = today.atStartOfDay();
        for (int hour = 0; hour < 24; hour++) {
            LocalDateTime bucket = start.plusHours(hour);
            trend.add(new ApiRequestTrendPoint(bucket.toString(), recorded.getOrDefault(bucket, 0L)));
        }
        return trend;
    }

    private List<ApiRequestTrendPoint> dailyTrend(String range, LocalDate today, Instant from, ZoneId zone) {
        int days = "7d".equals(range) ? 7 : 30;
        Map<LocalDate, Long> recorded = new HashMap<>();
        for (TrendRow row : mapper.dailyTrend(from, zone.getId())) {
            recorded.put(row.bucket().toLocalDate(), row.total());
        }
        List<ApiRequestTrendPoint> trend = new ArrayList<>();
        for (LocalDate day = today.minusDays(days - 1L); !day.isAfter(today); day = day.plusDays(1)) {
            trend.add(new ApiRequestTrendPoint(day.toString(), recorded.getOrDefault(day, 0L)));
        }
        return trend;
    }

    private List<ApiRequestTrendPoint> monthlyTrend(String range, LocalDate today, Instant from, ZoneId zone) {
        LocalDate startMonth;
        if ("all".equals(range)) {
            Instant earliest = mapper.earliestOccurredAt();
            if (earliest == null) {
                return List.of();
            }
            startMonth = LocalDate.ofInstant(earliest, zone).withDayOfMonth(1);
        } else {
            startMonth = today.minusMonths(11).withDayOfMonth(1);
        }
        Map<LocalDate, Long> recorded = new HashMap<>();
        for (TrendRow row : mapper.monthlyTrend(from, zone.getId())) {
            recorded.put(row.bucket().toLocalDate(), row.total());
        }
        List<ApiRequestTrendPoint> trend = new ArrayList<>();
        for (LocalDate month = startMonth; !month.isAfter(today); month = month.plusMonths(1)) {
            trend.add(new ApiRequestTrendPoint(month.toString(), recorded.getOrDefault(month, 0L)));
        }
        return trend;
    }
}