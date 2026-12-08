package cn.tolim.brainid.communal.core.id;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class SnowflakeIdGeneratorTest {

    @Test
    void generatesMonotonicallyIncreasingIds() {
        SnowflakeIdGenerator generator = new SnowflakeIdGenerator(1);
        long previous = generator.nextId();
        for (int i = 0; i < 10_000; i++) {
            long current = generator.nextId();
            assertThat(current).isGreaterThan(previous);
            previous = current;
        }
    }

    @Test
    void generatesUniqueIdsAcrossThreads() throws Exception {
        SnowflakeIdGenerator generator = new SnowflakeIdGenerator(2);
        Set<Long> ids = ConcurrentHashMap.newKeySet();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var futures = IntStream.range(0, 8)
                    .mapToObj(worker -> executor.submit(() -> {
                        for (int i = 0; i < 2_000; i++) {
                            ids.add(generator.nextId());
                        }
                    }))
                    .toList();
            for (Future<?> future : futures) {
                future.get();
            }
        }
        assertThat(ids).hasSize(16_000);
    }

    @Test
    void rejectsNodeIdOutOfRange() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SnowflakeIdGenerator(-1))
                .withMessage("nodeId must be between 0 and 1023");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SnowflakeIdGenerator(1_024))
                .withMessage("nodeId must be between 0 and 1023");
    }

    @Test
    void failsWhenClockMovesBackwards() {
        AtomicLong now = new AtomicLong(1_000L);
        SnowflakeIdGenerator generator = new SnowflakeIdGenerator(0, 0L, now::get);
        generator.nextId();

        now.set(999L);

        assertThatIllegalStateException()
                .isThrownBy(generator::nextId)
                .withMessage("clock moved backwards by 1 ms");
    }

    @Test
    void failsWhenClockIsBeforeEpoch() {
        SnowflakeIdGenerator generator = new SnowflakeIdGenerator(0, 1_000L, () -> 999L);

        assertThatIllegalStateException()
                .isThrownBy(generator::nextId)
                .withMessage("clock is before the epoch");
    }

    @Test
    void waitsForNextMillisecondWhenSequenceOverflows() {
        AtomicInteger reads = new AtomicInteger();
        LongSupplier clock = () -> reads.incrementAndGet() <= 4_097 ? 1_000L : 1_001L;
        SnowflakeIdGenerator generator = new SnowflakeIdGenerator(0, 0L, clock);

        for (int i = 0; i < 4_096; i++) {
            generator.nextId();
        }

        assertThat(generator.nextId()).isEqualTo(1_001L << 22);
    }

    @Test
    void encodesTimestampNodeAndSequenceBits() {
        SnowflakeIdGenerator generator = new SnowflakeIdGenerator(1_023, 0L, () -> 1_000L);

        long first = generator.nextId();
        long second = generator.nextId();

        assertThat(first).isEqualTo((1_000L << 22) | (1_023L << 12));
        assertThat(second).isEqualTo(first | 1L);
    }

    @Test
    void startsTimelineWhenClockEqualsEpoch() {
        SnowflakeIdGenerator generator = new SnowflakeIdGenerator(2, 1_000L, () -> 1_000L);

        assertThat(generator.nextId()).isEqualTo(2L << 12);
        assertThat(generator.nextId()).isEqualTo((2L << 12) | 1L);
    }

    @Test
    void resumesAfterClockMovesBackwardsAndCatchesUp() {
        AtomicLong now = new AtomicLong(1_000L);
        SnowflakeIdGenerator generator = new SnowflakeIdGenerator(0, 0L, now::get);
        long first = generator.nextId();

        now.set(900L);
        assertThatIllegalStateException()
                .isThrownBy(generator::nextId)
                .withMessage("clock moved backwards by 100 ms");

        now.set(1_000L);
        assertThat(generator.nextId()).isEqualTo(first + 1);

        now.set(1_001L);
        assertThat(generator.nextId()).isEqualTo(1_001L << 22);
    }

    @Test
    void rejectsNegativeEpoch() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SnowflakeIdGenerator(0, -1L, () -> 0L))
                .withMessage("epochMillis must not be negative: -1");
    }
}