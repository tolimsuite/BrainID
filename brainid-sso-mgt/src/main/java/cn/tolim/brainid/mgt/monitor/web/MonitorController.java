package cn.tolim.brainid.mgt.monitor.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.core.page.PageQuery;
import cn.tolim.brainid.communal.core.page.PageResult;
import cn.tolim.brainid.communal.core.text.Texts;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.monitor.service.ApiRequestLogService;
import cn.tolim.brainid.mgt.monitor.service.HostMonitorService;
import cn.tolim.brainid.mgt.monitor.service.RedisMonitorService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/monitor")
public final class MonitorController {

    private static final Set<String> REQUEST_RANGES =
            Set.of("today", "7d", "30d", "1y", "all");
    private static final Set<String> LOG_SORTS =
            Set.of("default", "time", "duration");
    private static final int MAX_DELETE_IDS = 500;

    private final HostMonitorService hostMonitor;
    private final RedisMonitorService redisMonitor;
    private final ApiRequestLogService apiRequests;
    private final SecurityAccess access;

    public MonitorController(
            HostMonitorService hostMonitor,
            RedisMonitorService redisMonitor,
            ApiRequestLogService apiRequests,
            SecurityAccess access) {
        this.hostMonitor = hostMonitor;
        this.redisMonitor = redisMonitor;
        this.apiRequests = apiRequests;
        this.access = access;
    }

    @GetMapping("/host")
    public HostOverviewResponse host() {
        access.requireLoginId();
        return hostMonitor.host();
    }

    @GetMapping("/api-requests")
    public ApiRequestOverviewResponse apiRequests(
            @RequestParam(name = "range", defaultValue = "7d") String range) {
        access.requireLoginId();
        if (!REQUEST_RANGES.contains(range)) {
            throw new ValidationException(
                    WebErrorCodes.INVALID_REQUEST, "range must be one of today, 7d, 30d, 1y, all");
        }
        return apiRequests.overview(range);
    }

    @GetMapping("/redis")
    public RedisOverviewResponse redis() {
        access.requireLoginId();
        return redisMonitor.redis();
    }

    @GetMapping("/redis/keys")
    public RedisKeyPage redisKeys(
            @RequestParam(name = "pattern", defaultValue = "*") String pattern,
            @RequestParam(name = "cursor", defaultValue = "0") String cursor,
            @RequestParam(name = "count", defaultValue = "100") int count,
            @RequestParam(name = "exact", defaultValue = "false") boolean exact) {
        access.requireLoginId();
        if (pattern.isBlank() || pattern.length() > 200) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST, "pattern must be 1-200 characters");
        }
        if (cursor.isBlank() || cursor.length() > 64) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST, "cursor must be 1-64 characters");
        }
        if (count < 1 || count > 500) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST, "count must be between 1 and 500");
        }
        return redisMonitor.keys(pattern, cursor, count, exact);
    }

    @GetMapping("/redis/keys/value")
    public RedisKeyValue redisKeyValue(@RequestParam("key") String key) {
        access.requireLoginId();
        requireValidKey(key);
        return redisMonitor.value(key);
    }

    @PostMapping("/redis/keys")
    public ResponseEntity<Void> createKey(@Valid @RequestBody RedisKeyCreateRequest request) {
        access.requireLoginId();
        redisMonitor.create(request.key(), request.value(), request.ttlSeconds());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @PutMapping("/redis/keys/value")
    public ResponseEntity<Void> updateKeyValue(@Valid @RequestBody RedisKeyValueUpdateRequest request) {
        access.requireLoginId();
        redisMonitor.updateValue(request.key(), request.value());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @PutMapping("/redis/keys/ttl")
    public ResponseEntity<Void> updateKeyTtl(@Valid @RequestBody RedisKeyTtlUpdateRequest request) {
        access.requireLoginId();
        redisMonitor.updateTtl(request.key(), request.ttlSeconds());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @DeleteMapping("/redis/keys")
    public ResponseEntity<Void> deleteKey(@RequestParam("key") String key) {
        access.requireLoginId();
        requireValidKey(key);
        redisMonitor.delete(key);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @PostMapping("/redis/keys/delete")
    public RedisKeyDeleteResult deleteKeys(@Valid @RequestBody RedisKeyDeleteRequest request) {
        access.requireLoginId();
        return new RedisKeyDeleteResult(redisMonitor.deleteMany(request.keys()));
    }

    @GetMapping("/api-request-logs")
    public ApiRequestLogPageResponse apiRequestLogs(
            @RequestParam(name = "requestId", required = false) String requestId,
            @RequestParam(name = "ip", required = false) String ip,
            @RequestParam(name = "path", required = false) String path,
            @RequestParam(name = "token", required = false) String token,
            @RequestParam(name = "userId", required = false) String userId,
            @RequestParam(name = "adminId", required = false) String adminId,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "status", required = false) Integer status,
            @RequestParam(name = "statusMin", required = false) Integer statusMin,
            @RequestParam(name = "statusMax", required = false) Integer statusMax,
            @RequestParam(name = "sort", defaultValue = "default") String sort,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        access.requireLoginId();
        PageResult<ApiRequestLogItem> result = apiRequests.search(
                logQuery(requestId, ip, path, token, userId, adminId, from, to, status, statusMin, statusMax),
                logSort(sort),
                pageQuery(page, size));
        return new ApiRequestLogPageResponse(result.items(), result.page(), result.size(), result.total());
    }

    @PostMapping("/api-request-logs/delete")
    public ApiRequestDeleteResult deleteApiRequestLogs(@RequestBody ApiRequestLogIdsRequest request) {
        access.requireLoginId();
        return new ApiRequestDeleteResult(apiRequests.deleteByIds(logIds(request.ids())));
    }

    @PostMapping("/api-request-logs/delete-range")
    public ApiRequestDeleteResult deleteApiRequestLogRange(@RequestBody ApiRequestLogFilterRequest request) {
        access.requireLoginId();
        ApiRequestLogQuery filter = logQuery(
                request.requestId(), request.ip(), request.path(), request.token(),
                request.userId(), request.adminId(), request.from(), request.to(), request.status(),
                null, null);
        if (!hasFilter(filter)) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST, "at least one filter is required");
        }
        return new ApiRequestDeleteResult(apiRequests.deleteRange(filter));
    }

    @GetMapping("/api-request-logs/export")
    public void exportApiRequestLogs(
            @RequestParam(name = "requestId", required = false) String requestId,
            @RequestParam(name = "ip", required = false) String ip,
            @RequestParam(name = "path", required = false) String path,
            @RequestParam(name = "token", required = false) String token,
            @RequestParam(name = "userId", required = false) String userId,
            @RequestParam(name = "adminId", required = false) String adminId,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "status", required = false) Integer status,
            @RequestParam(name = "statusMin", required = false) Integer statusMin,
            @RequestParam(name = "statusMax", required = false) Integer statusMax,
            HttpServletResponse response) throws IOException {
        access.requireLoginId();
        ApiRequestLogQuery filter = logQuery(
                requestId, ip, path, token, userId, adminId, from, to, status, statusMin, statusMax);
        String filename = "api-requests-" + DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
                .withZone(ZoneId.systemDefault())
                .format(Instant.now()) + ".csv";
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(filename, StandardCharsets.UTF_8)
                .build()
                .toString());
        apiRequests.writeCsv(filter, response.getWriter());
    }

    private static ApiRequestLogQuery logQuery(
            String requestId, String ip, String path, String token, String userId,
            String adminId, LocalDate from, LocalDate to, Integer status,
            Integer statusMin, Integer statusMax) {
        Long parsedRequestId = parseRequestId(requestId);
        requireMaxLength("ip", ip, 64);
        requireMaxLength("path", path, 512);
        requireMaxLength("token", token, 512);
        requireMaxLength("userId", userId, 64);
        requireMaxLength("adminId", adminId, 64);
        if (from != null && to != null && from.isAfter(to)) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST, "from must not be after to");
        }
        if (status != null && (status < 100 || status > 599)) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST, "status must be an HTTP status code");
        }
        if (statusMin != null && (statusMin < 100 || statusMin > 599)) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST, "statusMin must be an HTTP status code");
        }
        if (statusMax != null && (statusMax < 100 || statusMax > 599)) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST, "statusMax must be an HTTP status code");
        }
        if (statusMin != null && statusMax != null && statusMin > statusMax) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST, "statusMin must not exceed statusMax");
        }
        return new ApiRequestLogQuery(parsedRequestId, Texts.blankToNull(ip), Texts.blankToNull(path), Texts.blankToNull(token),
                Texts.blankToNull(userId), Texts.blankToNull(adminId), from, to, status, statusMin, statusMax);
    }

    private static Long parseRequestId(String value) {
        String text = Texts.blankToNull(value);
        if (text == null) {
            return null;
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST, "requestId must be numeric");
        }
    }

    private static List<Long> logIds(List<String> values) {
        if (values == null || values.isEmpty()) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST, "ids must not be empty");
        }
        if (values.size() > MAX_DELETE_IDS) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST,
                    "ids must not exceed " + MAX_DELETE_IDS);
        }
        LinkedHashSet<Long> ids = new LinkedHashSet<>();
        for (String value : values) {
            try {
                ids.add(Long.parseLong(value.strip()));
            } catch (NumberFormatException e) {
                throw new ValidationException(WebErrorCodes.INVALID_REQUEST, "ids must be numeric");
            }
        }
        return List.copyOf(ids);
    }

    private static PageQuery pageQuery(int page, int size) {
        if (page < 1) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST, "page must be at least 1");
        }
        if (size < 1 || size > PageQuery.MAX_SIZE) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST,
                    "size must be between 1 and " + PageQuery.MAX_SIZE);
        }
        return new PageQuery(page, size);
    }

    private static String logSort(String sort) {
        if (!LOG_SORTS.contains(sort)) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST,
                    "sort must be one of default, time, duration");
        }
        return sort;
    }

    private static boolean hasFilter(ApiRequestLogQuery filter) {
        return filter.requestId() != null
                || filter.ip() != null
                || filter.path() != null
                || filter.token() != null
                || filter.userId() != null
                || filter.adminId() != null
                || filter.from() != null
                || filter.to() != null
                || filter.status() != null;
    }

    private static void requireMaxLength(String field, String value, int max) {
        if (value != null && value.strip().length() > max) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST,
                    field + " must not exceed " + max + " characters");
        }
    }

    private static void requireValidKey(String key) {
        if (key.isBlank() || key.length() > 512) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST, "key must be 1-512 characters");
        }
    }
}