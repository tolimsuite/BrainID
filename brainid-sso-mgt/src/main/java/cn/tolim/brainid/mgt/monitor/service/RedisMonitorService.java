package cn.tolim.brainid.mgt.monitor.service;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import cn.tolim.brainid.mgt.monitor.service.RedisMetricsSampler.Sample;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.mgt.monitor.web.RedisCommandCount;
import cn.tolim.brainid.mgt.monitor.web.RedisKeyInfo;
import cn.tolim.brainid.mgt.monitor.web.RedisKeyPage;
import cn.tolim.brainid.mgt.monitor.web.RedisKeyValue;
import cn.tolim.brainid.mgt.monitor.web.RedisOverviewResponse;
import cn.tolim.brainid.mgt.monitor.web.RedisTrendPoint;
import io.lettuce.core.KeyScanCursor;
import io.lettuce.core.ScanArgs;
import io.lettuce.core.ScanCursor;
import io.lettuce.core.cluster.api.async.RedisClusterAsyncCommands;
import org.springframework.data.redis.connection.DataType;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import oshi.SystemInfo;

public final class RedisMonitorService {

    private static final int VALUE_LIMIT = 200;
    private static final int VALUE_LIMIT_CHARS = 16_384;

    private final RedisMetricsSampler sampler;
    private final StringRedisTemplate redisTemplate;
    private final SystemInfo systemInfo = new SystemInfo();

    public RedisMonitorService(RedisMetricsSampler sampler, StringRedisTemplate redisTemplate) {
        this.sampler = sampler;
        this.redisTemplate = redisTemplate;
    }

    public RedisOverviewResponse redis() {
        Properties info = readInfo(null);
        if (info == null) {
            throw new IllegalStateException("cannot read redis info for the redis board");
        }
        Properties commandStats = readInfo("commandstats");

        long hits = longValue(info, "keyspace_hits");
        long misses = longValue(info, "keyspace_misses");
        double hitRate = hits + misses == 0 ? 0 : hits * 100.0 / (hits + misses);

        List<RedisCommandCount> commands = commandCounts(commandStats);
        List<RedisTrendPoint> trend = sampler.trend().stream()
                .map(point -> new RedisTrendPoint(
                        point.time(),
                        point.qps(),
                        point.lookups(),
                        point.netInBytesPerSecond(),
                        point.netOutBytesPerSecond()))
                .toList();

        return new RedisOverviewResponse(
                longValue(info, "uptime_in_seconds"),
                keysCount(info),
                hits,
                misses,
                hitRate,
                longValue(info, "used_memory"),
                longValue(info, "used_memory_peak"),
                percentValue(info.getProperty("used_memory_dataset_perc")),
                doubleValue(info, "mem_fragmentation_ratio"),
                longValue(info, "used_memory_rss"),
                systemInfo.getHardware().getMemory().getTotal(),
                longValue(info, "maxmemory"),
                intValue(info, "connected_clients"),
                intValue(info, "maxclients"),
                longValue(info, "total_connections_received"),
                longValue(info, "total_commands_processed"),
                commands,
                trend,
                info.getProperty("redis_version"),
                info.getProperty("role"),
                info.getProperty("redis_mode"),
                longValue(info, "expired_keys"),
                info.getProperty("maxmemory_policy"),
                info.getProperty("rdb_last_bgsave_status"),
                "1".equals(info.getProperty("aof_enabled")),
                info.getProperty("aof_last_write_status"));
    }

    public void create(String key, String value, Long ttlSeconds) {
        if (ttlSeconds != null && ttlSeconds > 0) {
            redisTemplate.opsForValue().set(key, value, Duration.ofSeconds(ttlSeconds));
            return;
        }
        redisTemplate.opsForValue().set(key, value);
    }

    public void updateValue(String key, String value) {
        DataType type = redisTemplate.type(key);
        if (type != DataType.STRING) {
            throw new ValidationException(
                    cn.tolim.brainid.communal.web.error.WebErrorCodes.INVALID_REQUEST,
                    "only string values can be edited");
        }
        Long ttl = redisTemplate.getExpire(key, TimeUnit.SECONDS);
        redisTemplate.opsForValue().set(key, value);
        if (ttl != null && ttl > 0) {
            redisTemplate.expire(key, Duration.ofSeconds(ttl));
        }
    }

    public void updateTtl(String key, long ttlSeconds) {
        if (!Boolean.TRUE.equals(redisTemplate.hasKey(key))) {
            throw new NotFoundException("REDIS_KEY_NOT_FOUND", "the redis key does not exist");
        }
        if (ttlSeconds > 0) {
            redisTemplate.expire(key, Duration.ofSeconds(ttlSeconds));
            return;
        }
        redisTemplate.persist(key);
    }

    public void delete(String key) {
        redisTemplate.delete(key);
    }

    public int deleteMany(List<String> keys) {
        Long deleted = redisTemplate.delete(keys);
        return deleted == null ? 0 : deleted.intValue();
    }

    public void requireExistingKey(String key) {
        if (!Boolean.TRUE.equals(redisTemplate.hasKey(key))) {
            throw new NotFoundException("REDIS_KEY_NOT_FOUND", "the redis key does not exist");
        }
    }

    @SuppressWarnings("unchecked")
    public RedisKeyPage keys(String pattern, String cursor, int count, boolean exact) {
        if (exact) {
            return redisTemplate.execute((RedisCallback<RedisKeyPage>) connection -> {
                byte[] rawKey = pattern.getBytes(StandardCharsets.UTF_8);
                DataType type = connection.keyCommands().type(rawKey);
                if (type == DataType.NONE) {
                    return new RedisKeyPage("0", true, List.of());
                }
                Long ttl = connection.keyCommands().ttl(rawKey);
                return new RedisKeyPage("0", true, List.of(
                        new RedisKeyInfo(pattern, type.code(), ttl == null ? -2 : ttl)));
            });
        }
        return redisTemplate.execute((RedisCallback<RedisKeyPage>) connection -> {
            RedisClusterAsyncCommands<byte[], byte[]> commands =
                    (RedisClusterAsyncCommands<byte[], byte[]>) connection.getNativeConnection();
            KeyScanCursor<byte[]> scan;
            try {
                scan = commands.scan(
                        new ScanCursor(cursor, false),
                        new ScanArgs().match(pattern).limit(count)).get();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("redis scan interrupted", e);
            } catch (ExecutionException e) {
                throw new IllegalStateException("redis scan failed", e.getCause());
            }
            List<RedisKeyInfo> keys = new ArrayList<>();
            for (byte[] key : scan.getKeys()) {
                DataType type = connection.keyCommands().type(key);
                Long ttl = connection.keyCommands().ttl(key);
                keys.add(new RedisKeyInfo(
                        new String(key, StandardCharsets.UTF_8), type.code(), ttl == null ? -2 : ttl));
            }
            return new RedisKeyPage(scan.getCursor(), scan.isFinished(), keys);
        });
    }

    public RedisKeyValue value(String key) {
        byte[] rawKey = key.getBytes(StandardCharsets.UTF_8);
        return redisTemplate.execute((RedisCallback<RedisKeyValue>) connection -> {
            DataType type = connection.keyCommands().type(rawKey);
            if (type == DataType.NONE) {
                throw new NotFoundException("REDIS_KEY_NOT_FOUND", "the redis key does not exist");
            }
            Long ttl = connection.keyCommands().ttl(rawKey);
            String value = switch (type) {
                case STRING -> new String(
                        connection.stringCommands().get(rawKey), StandardCharsets.UTF_8);
                case HASH -> hashValue(connection, rawKey);
                case LIST -> listValue(connection, rawKey);
                case SET -> setValue(connection, rawKey);
                case ZSET -> zsetValue(connection, rawKey);
                default -> "";
            };
            return new RedisKeyValue(key, type.code(), ttl == null ? -2 : ttl, truncate(value));
        });
    }

    private Properties readInfo(String section) {
        return redisTemplate.execute((RedisCallback<Properties>) connection ->
                section == null ? connection.serverCommands().info() : connection.serverCommands().info(section));
    }

    private static long keysCount(Properties info) {
        long total = 0;
        for (String key : info.stringPropertyNames()) {
            if (!key.startsWith("db")) {
                continue;
            }
            String value = info.getProperty(key);
            if (value == null || !value.contains("keys=")) {
                continue;
            }
            int start = value.indexOf("keys=");
            int end = value.indexOf(',', start);
            String count = end < 0 ? value.substring(start + 5) : value.substring(start + 5, end);
            try {
                total += Long.parseLong(count.strip());
            } catch (NumberFormatException ignored) {
                // a db line without a numeric key count carries no keys to add
            }
        }
        return total;
    }

    private static List<RedisCommandCount> commandCounts(Properties stats) {
        if (stats == null) {
            return List.of();
        }
        List<RedisCommandCount> commands = new ArrayList<>();
        for (String key : stats.stringPropertyNames()) {
            if (!key.startsWith("cmdstat_")) {
                continue;
            }
            long calls = calls(stats.getProperty(key));
            if (calls > 0) {
                commands.add(new RedisCommandCount(key.substring("cmdstat_".length()).toUpperCase(), calls));
            }
        }
        commands.sort(Comparator.comparingLong(RedisCommandCount::calls).reversed());
        return commands;
    }

    private static long calls(String value) {
        if (value == null) {
            return 0;
        }
        int start = value.indexOf("calls=");
        if (start < 0) {
            return 0;
        }
        int end = value.indexOf(',', start);
        String count = end < 0 ? value.substring(start + 6) : value.substring(start + 6, end);
        try {
            return Long.parseLong(count.strip());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static long longValue(Properties info, String key) {
        String value = info.getProperty(key);
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            return Long.parseLong(value.strip());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static int intValue(Properties info, String key) {
        return (int) longValue(info, key);
    }

    private static double doubleValue(Properties info, String key) {
        String value = info.getProperty(key);
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            return Double.parseDouble(value.strip());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static double percentValue(String value) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            return Double.parseDouble(value.replace("%", "").strip());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String hashValue(RedisConnection connection, byte[] key) {
        StringBuilder builder = new StringBuilder();
        ScanOptions options = ScanOptions.scanOptions().count(VALUE_LIMIT).build();
        try (Cursor<Map.Entry<byte[], byte[]>> cursor = connection.hashCommands().hScan(key, options)) {
            int count = 0;
            while (cursor.hasNext() && count < VALUE_LIMIT) {
                Map.Entry<byte[], byte[]> entry = cursor.next();
                builder.append(new String(entry.getKey(), StandardCharsets.UTF_8))
                        .append(": ")
                        .append(new String(entry.getValue(), StandardCharsets.UTF_8))
                        .append('\n');
                count += 1;
            }
        }
        return builder.toString();
    }

    private static String listValue(RedisConnection connection, byte[] key) {
        List<byte[]> items = connection.listCommands().lRange(key, 0, VALUE_LIMIT - 1);
        StringBuilder builder = new StringBuilder();
        for (byte[] item : items) {
            builder.append(new String(item, StandardCharsets.UTF_8)).append('\n');
        }
        return builder.toString();
    }

    private static String setValue(RedisConnection connection, byte[] key) {
        StringBuilder builder = new StringBuilder();
        ScanOptions options = ScanOptions.scanOptions().count(VALUE_LIMIT).build();
        try (Cursor<byte[]> cursor = connection.setCommands().sScan(key, options)) {
            int count = 0;
            while (cursor.hasNext() && count < VALUE_LIMIT) {
                builder.append(new String(cursor.next(), StandardCharsets.UTF_8)).append('\n');
                count += 1;
            }
        }
        return builder.toString();
    }

    private static String zsetValue(RedisConnection connection, byte[] key) {
        Set<org.springframework.data.redis.connection.zset.Tuple> tuples =
                connection.zSetCommands().zRangeWithScores(key, 0, VALUE_LIMIT - 1);
        StringBuilder builder = new StringBuilder();
        for (var tuple : tuples) {
            builder.append(new String(tuple.getValue(), StandardCharsets.UTF_8));
            if (tuple.getScore() != null) {
                builder.append(" (").append(tuple.getScore()).append(')');
            }
            builder.append('\n');
        }
        return builder.toString();
    }

    private static String truncate(String value) {
        if (value.length() <= VALUE_LIMIT_CHARS) {
            return value;
        }
        return value.substring(0, VALUE_LIMIT_CHARS) + "... (truncated)";
    }
}
