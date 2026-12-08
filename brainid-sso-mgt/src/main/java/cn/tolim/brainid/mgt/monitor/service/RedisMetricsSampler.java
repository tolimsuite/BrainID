package cn.tolim.brainid.mgt.monitor.service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Properties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;

public final class RedisMetricsSampler {

    private static final Logger log = LoggerFactory.getLogger(RedisMetricsSampler.class);

    private static final int CAPACITY = 360;
    private static final long SAMPLE_INTERVAL_MILLIS = 30_000L;

    private final StringRedisTemplate redisTemplate;
    private final Deque<Sample> samples = new ArrayDeque<>();

    private long previousCommands;
    private long previousLookups;
    private long previousNetIn;
    private long previousNetOut;
    private long previousSampleAt;
    private volatile Sample latest;

    public RedisMetricsSampler(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        Properties info = readInfo();
        this.previousCommands = longValue(info, "total_commands_processed");
        this.previousLookups = longValue(info, "keyspace_hits") + longValue(info, "keyspace_misses");
        this.previousNetIn = longValue(info, "total_net_input_bytes");
        this.previousNetOut = longValue(info, "total_net_output_bytes");
        this.previousSampleAt = System.currentTimeMillis();
        this.latest = new Sample(Instant.now(), 0, 0, 0, 0);
    }

    @Scheduled(fixedRate = SAMPLE_INTERVAL_MILLIS, initialDelay = SAMPLE_INTERVAL_MILLIS)
    public void sample() {
        Properties info = readInfo();
        if (info == null) {
            return;
        }
        long commands = longValue(info, "total_commands_processed");
        long lookups = longValue(info, "keyspace_hits") + longValue(info, "keyspace_misses");
        long netIn = longValue(info, "total_net_input_bytes");
        long netOut = longValue(info, "total_net_output_bytes");
        long now = System.currentTimeMillis();
        double elapsedSeconds = Math.max(now - previousSampleAt, 1) / 1000.0;

        Sample sample = new Sample(
                Instant.now(),
                Math.max(commands - previousCommands, 0) / elapsedSeconds,
                Math.max(lookups - previousLookups, 0),
                Math.max(netIn - previousNetIn, 0) / elapsedSeconds,
                Math.max(netOut - previousNetOut, 0) / elapsedSeconds);
        synchronized (samples) {
            samples.addLast(sample);
            while (samples.size() > CAPACITY) {
                samples.removeFirst();
            }
        }
        latest = sample;
        previousCommands = commands;
        previousLookups = lookups;
        previousNetIn = netIn;
        previousNetOut = netOut;
        previousSampleAt = now;
    }

    public Sample latest() {
        return latest;
    }

    public List<Sample> trend() {
        synchronized (samples) {
            return new ArrayList<>(samples);
        }
    }

    private Properties readInfo() {
        try {
            return redisTemplate.execute((RedisCallback<Properties>) connection -> connection.serverCommands().info());
        } catch (RuntimeException e) {
            log.warn("cannot read redis info for the redis board", e);
            return null;
        }
    }

    private static long longValue(Properties info, String key) {
        if (info == null) {
            return 0;
        }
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

    public record Sample(
            Instant time,
            double qps,
            long lookups,
            double netInBytesPerSecond,
            double netOutBytesPerSecond) {
    }
}