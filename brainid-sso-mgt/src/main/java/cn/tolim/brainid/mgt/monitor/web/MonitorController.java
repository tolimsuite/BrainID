package cn.tolim.brainid.mgt.monitor.web;

import java.util.Set;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.monitor.service.ApiRequestLogService;
import cn.tolim.brainid.mgt.monitor.service.HostMonitorService;
import cn.tolim.brainid.mgt.monitor.service.RedisMonitorService;
import jakarta.validation.Valid;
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

    private static void requireValidKey(String key) {
        if (key.isBlank() || key.length() > 512) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST, "key must be 1-512 characters");
        }
    }
}