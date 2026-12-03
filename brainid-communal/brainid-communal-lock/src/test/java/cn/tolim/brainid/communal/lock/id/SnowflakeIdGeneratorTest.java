package cn.tolim.brainid.communal.lock.id;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SnowflakeIdGeneratorTest {

    private static final Instant EPOCH = Instant.parse("2020-01-01T00:00:00Z");

    @Test
    void generatesUniqueIds() {
        SnowflakeIdGenerator generator = new SnowflakeIdGenerator(1L, 1L, EPOCH);
        Set<Long> ids = ConcurrentHashMap.newKeySet();

        IntStream.range(0, 10000).forEach(index -> ids.add(generator.nextId()));

        assertThat(ids).hasSize(10000);
    }

    @Test
    void generatesStrictlyIncreasingIdsFromSameInstance() {
        SnowflakeIdGenerator generator = new SnowflakeIdGenerator(2L, 3L, EPOCH);
        long previous = generator.nextId();

        for (int index = 0; index < 10000; index++) {
            long current = generator.nextId();
            assertThat(current).isGreaterThan(previous);
            previous = current;
        }
    }

    @Test
    void generatesUniqueIdsUnderConcurrency() throws Exception {
        SnowflakeIdGenerator generator = new SnowflakeIdGenerator(4L, 5L, EPOCH);
        Set<Long> ids = ConcurrentHashMap.newKeySet();
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            for (int worker = 0; worker < 8; worker++) {
                executor.submit(() -> {
                    for (int index = 0; index < 2000; index++) {
                        ids.add(generator.nextId());
                    }
                });
            }
            executor.shutdown();
            assertThat(executor.awaitTermination(30, TimeUnit.SECONDS)).isTrue();
        } finally {
            executor.shutdownNow();
        }

        assertThat(ids).hasSize(16000);
    }

    @Test
    void returnsIdString() {
        SnowflakeIdGenerator generator = new SnowflakeIdGenerator(0L, 0L, EPOCH);

        String id = generator.nextIdString();

        assertThat(Long.parseLong(id)).isPositive();
    }

    @Test
    void rejectsWorkerIdOutsideSupportedRange() {
        assertThatThrownBy(() -> new SnowflakeIdGenerator(32L, 0L, EPOCH))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("workerId");
        assertThatThrownBy(() -> new SnowflakeIdGenerator(-1L, 0L, EPOCH))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("workerId");
    }

    @Test
    void rejectsDatacenterIdOutsideSupportedRange() {
        assertThatThrownBy(() -> new SnowflakeIdGenerator(0L, 32L, EPOCH))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("datacenterId");
        assertThatThrownBy(() -> new SnowflakeIdGenerator(0L, -1L, EPOCH))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("datacenterId");
    }

    @Test
    void rejectsNullEpoch() {
        assertThatThrownBy(() -> new SnowflakeIdGenerator(0L, 0L, (Instant) null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("epoch");
    }

    @Test
    void rejectsEpochInFuture() {
        Instant futureEpoch = Instant.now().plusSeconds(60);

        assertThatThrownBy(() -> new SnowflakeIdGenerator(0L, 0L, futureEpoch))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("epoch");
    }
}
