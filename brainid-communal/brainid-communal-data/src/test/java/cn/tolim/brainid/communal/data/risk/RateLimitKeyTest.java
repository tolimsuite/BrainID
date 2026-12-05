package cn.tolim.brainid.communal.data.risk;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RateLimitKeyTest {

    private static final Instant NOW = Instant.parse("2026-12-01T00:00:42Z");

    @Test
    void computesWindowIndexFromEpochSeconds() {
        assertThat(FixedWindow.windowIndex(NOW, 60)).isEqualTo(NOW.getEpochSecond() / 60);
        assertThat(FixedWindow.windowIndex(Instant.parse("2026-12-01T00:01:42Z"), 60))
                .isEqualTo(FixedWindow.windowIndex(NOW, 60) + 1);
    }

    @Test
    void buildsLowercaseInstanceScopedKey() {
        assertThat(FixedWindow.key("LOGIN", "inst-1", "203.0.113.5", 29673600L))
                .isEqualTo("brainid:rate:login:inst-1:203.0.113.5:29673600");
    }

    @Test
    void retryAfterCountsSecondsToWindowEnd() {
        assertThat(FixedWindow.retryAfterSeconds(NOW, 60)).isEqualTo(18);
    }

    @Test
    void retryAfterNeverReturnsZeroAtWindowBoundary() {
        assertThat(FixedWindow.retryAfterSeconds(Instant.parse("2026-12-01T00:01:00Z"), 60))
                .isEqualTo(60);
    }

    @Test
    void rejectsNonPositiveWindow() {
        assertThatThrownBy(() -> FixedWindow.windowIndex(NOW, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("positive");
    }

    @Test
    void allowsRequestsUpToTheLimitAndRejectsTheNextOne() {
        FakeCounter counter = new FakeCounter();
        RateLimitGuard guard = new RateLimitGuard(counter);
        RateLimitRule rule = new RateLimitRule("rule-1", "inst-1", "login", RateLimitScope.LOGIN,
                2, 60, 1, null, null);

        RateLimitGuard.RateLimitDecision first =
                guard.check(rule, "inst-1", "203.0.113.5", NOW);
        RateLimitGuard.RateLimitDecision second =
                guard.check(rule, "inst-1", "203.0.113.5", NOW);
        RateLimitGuard.RateLimitDecision third =
                guard.check(rule, "inst-1", "203.0.113.5", NOW);

        assertThat(first.allowed()).isTrue();
        assertThat(second.allowed()).isTrue();
        assertThat(third.allowed()).isFalse();
        assertThat(third.retryAfterSeconds()).isEqualTo(18);
        assertThat(counter.incrementedKeys()).containsOnlyKeys(
                "brainid:rate:login:inst-1:203.0.113.5:" + FixedWindow.windowIndex(NOW, 60));
    }

    @Test
    void separatesIdentitiesWindowsAndInstitutions() {
        FakeCounter counter = new FakeCounter();
        RateLimitGuard guard = new RateLimitGuard(counter);
        RateLimitRule rule = new RateLimitRule("rule-1", "*", "login", RateLimitScope.LOGIN,
                1, 60, 1, null, null);

        guard.check(rule, "inst-1", "203.0.113.5", NOW);
        RateLimitGuard.RateLimitDecision otherIdentity =
                guard.check(rule, "inst-1", "203.0.113.6", NOW);
        RateLimitGuard.RateLimitDecision nextWindow =
                guard.check(rule, "inst-1", "203.0.113.5", NOW.plusSeconds(60));
        RateLimitGuard.RateLimitDecision otherInstance =
                guard.check(rule, "inst-2", "203.0.113.5", NOW);

        assertThat(otherIdentity.allowed()).isTrue();
        assertThat(nextWindow.allowed()).isTrue();
        assertThat(otherInstance.allowed()).isTrue();
        assertThat(counter.incrementedKeys()).containsOnlyKeys(
                "brainid:rate:login:inst-1:203.0.113.5:" + FixedWindow.windowIndex(NOW, 60),
                "brainid:rate:login:inst-1:203.0.113.6:" + FixedWindow.windowIndex(NOW, 60),
                "brainid:rate:login:inst-1:203.0.113.5:"
                        + FixedWindow.windowIndex(NOW.plusSeconds(60), 60),
                "brainid:rate:login:inst-2:203.0.113.5:" + FixedWindow.windowIndex(NOW, 60));
    }

    @Test
    void fallsBackToTheRuleOwnerForAPreAuthenticationRequest() {
        FakeCounter counter = new FakeCounter();
        RateLimitGuard guard = new RateLimitGuard(counter);
        RateLimitRule rule = new RateLimitRule("rule-1", "inst-9", "login", RateLimitScope.LOGIN,
                2, 60, 1, null, null);

        guard.check(rule, null, "203.0.113.5", NOW);

        assertThat(counter.incrementedKeys()).containsOnlyKeys(
                "brainid:rate:login:inst-9:203.0.113.5:" + FixedWindow.windowIndex(NOW, 60));
    }

    private static final class FakeCounter implements RateLimiter {

        private final Map<String, Long> counts = new LinkedHashMap<>();

        @Override
        public long increment(String key, long amount, int windowSeconds) {
            return counts.merge(key, amount, Long::sum);
        }

        private Map<String, Long> incrementedKeys() {
            return new LinkedHashMap<>(counts);
        }
    }
}