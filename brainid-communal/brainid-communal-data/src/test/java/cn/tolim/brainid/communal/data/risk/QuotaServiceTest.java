package cn.tolim.brainid.communal.data.risk;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuotaServiceTest {

    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-15T10:15:30Z"), ZoneOffset.UTC);
    private static final int SECONDS_TO_NEXT_MONTH = 1_431_870;

    @Test
    void isNoOpWithoutEnabledQuotaRow() {
        FakeCounter counter = new FakeCounter();
        QuotaServiceImpl service = new QuotaServiceImpl(
                new FakeQuotaStore(null), counter, CLOCK);

        service.check("inst-1", "openapi.requests", 1);

        assertThat(counter.counts).isEmpty();
    }

    @Test
    void countsTheRequestedIncrementAgainstTheMonthlyQuotaKey() {
        FakeCounter counter = new FakeCounter();
        Quota quota = new Quota("quota-1", "inst-1", "openapi.requests", 10, 1, null, null);
        QuotaServiceImpl service = new QuotaServiceImpl(
                new FakeQuotaStore(quota), counter, CLOCK);

        service.check("inst-1", "openapi.requests", 4);
        service.check("inst-1", "openapi.requests", 6);

        assertThat(counter.counts)
                .containsExactly(Map.entry("brainid:quota:inst-1:openapi.requests:202612", 10L));
        assertThat(counter.windowSeconds)
                .containsEntry("brainid:quota:inst-1:openapi.requests:202612",
                        SECONDS_TO_NEXT_MONTH);
        assertThat(counter.amounts)
                .containsExactly(4L, 6L);
    }

    @Test
    void rejectsATamperedNegativeIncrement() {
        QuotaServiceImpl service = new QuotaServiceImpl(
                new FakeQuotaStore(new Quota("quota-1", "inst-1", "openapi.requests", 2, 1, null,
                        null)), new FakeCounter(), CLOCK);

        assertThatThrownBy(() -> service.check("inst-1", "openapi.requests", -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("negative");
    }

    @Test
    void rejectsUsageAboveTheConfiguredMaximum() {
        FakeCounter counter = new FakeCounter();
        Quota quota = new Quota("quota-1", "inst-1", "openapi.requests", 2, 1, null, null);
        QuotaServiceImpl service = new QuotaServiceImpl(
                new FakeQuotaStore(quota), counter, CLOCK);

        service.check("inst-1", "openapi.requests", 1);
        service.check("inst-1", "openapi.requests", 1);

        assertThatThrownBy(() -> service.check("inst-1", "openapi.requests", 1))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("openapi.requests")
                .hasMessageContaining("202612")
                .satisfies(exception -> assertThat(((ValidationException) exception).getCode())
                        .isEqualTo("QUOTA_EXCEEDED"));
    }

    private static final class FakeCounter implements RateLimiter {

        private final Map<String, Long> counts = new LinkedHashMap<>();
        private final Map<String, Integer> windowSeconds = new LinkedHashMap<>();
        private final List<Long> amounts = new ArrayList<>();

        @Override
        public long increment(String key, long amount, int window) {
            windowSeconds.put(key, window);
            amounts.add(amount);
            return counts.merge(key, amount, Long::sum);
        }
    }

    private static final class FakeQuotaStore implements QuotaStore {

        private final Quota enabled;

        private FakeQuotaStore(Quota enabled) {
            this.enabled = enabled;
        }

        @Override
        public Optional<Quota> findEnabled(String instId, String quotaKey) {
            return enabled == null ? Optional.empty() : Optional.of(enabled);
        }

        @Override
        public List<Quota> page(String instId, int offset, int limit) {
            throw new UnsupportedOperationException("page is not used by the quota check");
        }

        @Override
        public long count(String instId) {
            throw new UnsupportedOperationException("count is not used by the quota check");
        }

        @Override
        public Optional<Quota> find(String id, String instId) {
            throw new UnsupportedOperationException("find is not used by the quota check");
        }

        @Override
        public boolean exists(String instId, String quotaKey, String excludeId) {
            throw new UnsupportedOperationException("exists is not used by the quota check");
        }

        @Override
        public void insert(Quota quota) {
            throw new UnsupportedOperationException("insert is not used by the quota check");
        }

        @Override
        public boolean update(Quota quota) {
            throw new UnsupportedOperationException("update is not used by the quota check");
        }

        @Override
        public boolean delete(String id, String instId) {
            throw new UnsupportedOperationException("delete is not used by the quota check");
        }
    }
}