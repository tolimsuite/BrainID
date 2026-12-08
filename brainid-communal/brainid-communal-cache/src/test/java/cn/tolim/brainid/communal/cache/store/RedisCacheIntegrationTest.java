package cn.tolim.brainid.communal.cache.store;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import cn.tolim.brainid.communal.cache.error.CacheException;
import cn.tolim.brainid.communal.cache.key.CacheKey;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

class RedisCacheIntegrationTest {

    private static final int REDIS_PORT = 6379;
    private static final Duration TTL = Duration.ofMinutes(5);

    private static GenericContainer<?> redis;
    private static LettuceConnectionFactory connectionFactory;
    private static StringRedisTemplate redisTemplate;
    private static Cache cache;

    @BeforeAll
    static void startRedis() {
        redis = new GenericContainer<>(DockerImageName.parse("redis:8-alpine"))
                .withExposedPorts(REDIS_PORT)
                .waitingFor(Wait.forListeningPort());
        redis.start();
        connectionFactory = new LettuceConnectionFactory(redis.getHost(), redis.getMappedPort(REDIS_PORT));
        connectionFactory.afterPropertiesSet();
        redisTemplate = new StringRedisTemplate(connectionFactory);
        cache = new RedisCache(redisTemplate, JsonMapper.builder().build());
    }

    @AfterAll
    static void stopRedis() {
        connectionFactory.destroy();
        redis.stop();
    }

    @Test
    void roundTripsStoredRecordWithNestedList() {
        CacheKey key = CacheKey.of("sso", "session", "subject-1");
        SessionSnapshot snapshot = new SessionSnapshot("subject-1", 3, List.of("admin", "auditor"));

        cache.put(key, snapshot, TTL);

        assertThat(cache.get(key, SessionSnapshot.class)).contains(snapshot);
    }

    @Test
    void storesJsonTextUnderTheCanonicalKey() {
        CacheKey key = CacheKey.of("sso", "session", "raw-value");

        cache.put(key, new SessionSnapshot("subject-2", 1, List.of("admin")), TTL);

        assertThat(redisTemplate.opsForValue().get(key.value()))
                .contains("\"subjectId\":\"subject-2\"")
                .contains("\"roles\":[\"admin\"]");
    }

    @Test
    void returnsEmptyForMissingKey() {
        assertThat(cache.get(CacheKey.of("sso", "session", "missing"), SessionSnapshot.class)).isEmpty();
    }

    @Test
    void reportsExistenceForStoredAndMissingKeys() {
        CacheKey stored = CacheKey.of("sso", "token", "exists");
        cache.put(stored, "value", TTL);

        assertThat(cache.exists(stored)).isTrue();
        assertThat(cache.exists(CacheKey.of("sso", "token", "never-stored"))).isFalse();
    }

    @Test
    void removesKeyOnDelete() {
        CacheKey key = CacheKey.of("sso", "token", "delete");
        cache.put(key, "value", TTL);

        assertThat(cache.delete(key)).isTrue();
        assertThat(cache.exists(key)).isFalse();
        assertThat(cache.get(key, String.class)).isEmpty();
    }

    @Test
    void reportsMissingKeyOnDeleteAsFalse() {
        assertThat(cache.delete(CacheKey.of("sso", "token", "delete-missing"))).isFalse();
    }

    @Test
    void storesKeyWithRequestedTtl() {
        CacheKey key = CacheKey.of("sso", "session", "ttl");
        cache.put(key, "value", Duration.ofSeconds(90));

        Long remainingMillis = redisTemplate.getExpire(key.value(), TimeUnit.MILLISECONDS);

        assertThat(remainingMillis).isBetween(80_000L, 90_000L);
    }

    @Test
    void putIfAbsentReturnsFalseAndPreservesExistingValue() {
        CacheKey key = CacheKey.of("sso", "lock", "present");
        cache.put(key, "first", TTL);

        assertThat(cache.putIfAbsent(key, "second", TTL)).isFalse();
        assertThat(cache.get(key, String.class)).contains("first");
    }

    @Test
    void putIfAbsentStoresValueWhenKeyAbsent() {
        CacheKey key = CacheKey.of("sso", "lock", "absent");

        assertThat(cache.putIfAbsent(key, "first", TTL)).isTrue();
        assertThat(cache.get(key, String.class)).contains("first");
    }

    @Test
    void getAndDeleteReturnsValueOnlyOnce() {
        CacheKey key = CacheKey.of("sso", "verification", "code-1");
        cache.put(key, "123456", TTL);

        assertThat(cache.getAndDelete(key, String.class)).contains("123456");
        assertThat(cache.getAndDelete(key, String.class)).isEmpty();
        assertThat(cache.exists(key)).isFalse();
    }

    @Test
    void rejectsNullTtl() {
        CacheKey key = CacheKey.of("sso", "session", "null-ttl");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> cache.put(key, "value", null))
                .withMessageContaining("ttl must not be null");
        assertThat(cache.exists(key)).isFalse();
    }

    @Test
    void rejectsZeroTtl() {
        CacheKey key = CacheKey.of("sso", "session", "zero-ttl");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> cache.put(key, "value", Duration.ZERO))
                .withMessageContaining("ttl must be positive");
        assertThat(cache.exists(key)).isFalse();
    }

    @Test
    void rejectsNegativeTtl() {
        CacheKey key = CacheKey.of("sso", "session", "negative-ttl");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> cache.put(key, "value", Duration.ofSeconds(-1)))
                .withMessageContaining("ttl must be positive")
                .withMessageContaining("PT-1S");
        assertThat(cache.exists(key)).isFalse();
    }

    @Test
    void rejectsSubMillisecondTtl() {
        CacheKey key = CacheKey.of("sso", "session", "sub-millisecond-ttl");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> cache.put(key, "value", Duration.ofNanos(500_000)))
                .withMessageContaining("at least 1 millisecond");
        assertThat(cache.exists(key)).isFalse();
    }

    @Test
    void rejectsNullValue() {
        CacheKey key = CacheKey.of("sso", "session", "null-value");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> cache.put(key, null, TTL))
                .withMessageContaining("value must not be null");
        assertThat(cache.exists(key)).isFalse();
    }

    @Test
    void putIfAbsentRejectsZeroTtl() {
        CacheKey key = CacheKey.of("sso", "lock", "zero-ttl");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> cache.putIfAbsent(key, "value", Duration.ZERO))
                .withMessageContaining("ttl must be positive");
        assertThat(cache.exists(key)).isFalse();
    }

    @Test
    void putIfAbsentRejectsNullValue() {
        CacheKey key = CacheKey.of("sso", "lock", "null-value");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> cache.putIfAbsent(key, null, TTL))
                .withMessageContaining("value must not be null");
        assertThat(cache.exists(key)).isFalse();
    }

    @Test
    void wrapsUndecodableValueInCacheExceptionNamingKeyAndType() {
        CacheKey key = CacheKey.of("sso", "session", "codec-mismatch");
        cache.put(key, new SessionSnapshot("subject-9", 1, List.of("admin")), TTL);

        assertThatThrownBy(() -> cache.get(key, String.class))
                .isInstanceOf(CacheException.class)
                .hasMessageContaining(key.value())
                .hasMessageContaining(String.class.getName())
                .hasCauseInstanceOf(JacksonException.class);
    }

    @Test
    void incrementCreatesCounterWithTtl() {
        CacheKey key = CacheKey.of("sso", "attempts", "create");

        assertThat(cache.increment(key, 1, Duration.ofSeconds(90))).isEqualTo(1);

        assertThat(cache.get(key, Long.class)).contains(1L);
        assertThat(redisTemplate.getExpire(key.value(), TimeUnit.MILLISECONDS))
                .isBetween(80_000L, 90_000L);
    }

    @Test
    void incrementAccumulatesWithoutResettingTtl() {
        CacheKey key = CacheKey.of("sso", "attempts", "accumulate");
        cache.increment(key, 5, Duration.ofSeconds(90));
        Long ttlBefore = redisTemplate.getExpire(key.value(), TimeUnit.MILLISECONDS);

        assertThat(cache.increment(key, 3, Duration.ofSeconds(90))).isEqualTo(8);

        Long ttlAfter = redisTemplate.getExpire(key.value(), TimeUnit.MILLISECONDS);
        assertThat(cache.get(key, Long.class)).contains(8L);
        assertThat(ttlAfter).isPositive().isLessThanOrEqualTo(ttlBefore);
    }

    @Test
    void incrementIsAtomicUnderConcurrency() throws Exception {
        CacheKey key = CacheKey.of("sso", "attempts", "concurrent");
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            List<Future<Long>> results = new ArrayList<>();
            for (int attempt = 0; attempt < 200; attempt++) {
                results.add(executor.submit(() -> cache.increment(key, 1, Duration.ofMinutes(5))));
            }
            for (Future<Long> result : results) {
                result.get();
            }
        } finally {
            executor.shutdown();
        }

        assertThat(cache.get(key, Long.class)).contains(200L);
    }

    @Test
    void incrementRejectsNonPositiveDelta() {
        CacheKey zeroDelta = CacheKey.of("sso", "attempts", "zero-delta");
        CacheKey negativeDelta = CacheKey.of("sso", "attempts", "negative-delta");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> cache.increment(zeroDelta, 0, TTL))
                .withMessageContaining("delta must be positive");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> cache.increment(negativeDelta, -1, TTL))
                .withMessageContaining("delta must be positive");
        assertThat(cache.exists(zeroDelta)).isFalse();
        assertThat(cache.exists(negativeDelta)).isFalse();
    }

    @Test
    void incrementRejectsInvalidTtl() {
        CacheKey nullTtl = CacheKey.of("sso", "attempts", "null-increment-ttl");
        CacheKey zeroTtl = CacheKey.of("sso", "attempts", "zero-increment-ttl");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> cache.increment(nullTtl, 1, null))
                .withMessageContaining("ttl must not be null");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> cache.increment(zeroTtl, 1, Duration.ZERO))
                .withMessageContaining("ttl must be positive");
        assertThat(cache.exists(nullTtl)).isFalse();
        assertThat(cache.exists(zeroTtl)).isFalse();
    }

    record SessionSnapshot(String subjectId, int revision, List<String> roles) {
    }
}