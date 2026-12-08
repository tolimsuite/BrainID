package cn.tolim.brainid.synchronizer.dingtalk.token;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;

import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkTokenException;
import org.junit.jupiter.api.Test;

class CachingDingTalkTokenSourceTest {

    private static final Instant NOW = Instant.parse("2030-01-01T00:00:00Z");
    private static final Duration LIFETIME = Duration.ofSeconds(100);
    private static final Duration MARGIN = Duration.ofSeconds(10);

    private final MutableClock clock = new MutableClock(NOW);

    @Test
    void cachesTokenWithinLifetime() {
        RefreshingTokenClient client = new RefreshingTokenClient(clock, LIFETIME);
        CachingDingTalkTokenSource source = new CachingDingTalkTokenSource(client, MARGIN, clock);

        DingTalkAccessToken first = source.token();
        DingTalkAccessToken second = source.token();

        assertThat(second).isSameAs(first);
        assertThat(client.fetches()).isEqualTo(1);
    }

    @Test
    void refreshesTokenInsideSafetyMargin() {
        RefreshingTokenClient client = new RefreshingTokenClient(clock, LIFETIME);
        CachingDingTalkTokenSource source = new CachingDingTalkTokenSource(client, MARGIN, clock);

        DingTalkAccessToken first = source.token();
        clock.advance(Duration.ofSeconds(89));
        assertThat(source.token()).isSameAs(first);

        clock.advance(Duration.ofSeconds(1));
        DingTalkAccessToken refreshed = source.token();

        assertThat(refreshed).isNotSameAs(first);
        assertThat(client.fetches()).isEqualTo(2);
    }

    @Test
    void refreshesExpiredToken() {
        RefreshingTokenClient client = new RefreshingTokenClient(clock, LIFETIME);
        CachingDingTalkTokenSource source = new CachingDingTalkTokenSource(client, MARGIN, clock);

        source.token();
        clock.advance(LIFETIME);

        source.token();

        assertThat(client.fetches()).isEqualTo(2);
    }

    @Test
    void refreshesAfterInvalidation() {
        RefreshingTokenClient client = new RefreshingTokenClient(clock, LIFETIME);
        CachingDingTalkTokenSource source = new CachingDingTalkTokenSource(client, MARGIN, clock);

        DingTalkAccessToken first = source.token();
        source.invalidate(first);

        assertThat(source.token()).isNotSameAs(first);
        assertThat(client.fetches()).isEqualTo(2);
    }

    @Test
    void ignoresInvalidationOfStaleToken() {
        RefreshingTokenClient client = new RefreshingTokenClient(clock, LIFETIME);
        CachingDingTalkTokenSource source = new CachingDingTalkTokenSource(client, MARGIN, clock);

        DingTalkAccessToken first = source.token();
        source.invalidate(first);
        DingTalkAccessToken second = source.token();

        source.invalidate(first);

        assertThat(source.token()).isSameAs(second);
        assertThat(client.fetches()).isEqualTo(2);
    }

    @Test
    void rejectsFetchedTokenInsideSafetyMargin() {
        DingTalkAccessToken shortLived = new DingTalkAccessToken(
                "short-lived-token", NOW.plusSeconds(5));
        FixedTokenClient client = new FixedTokenClient(shortLived);
        CachingDingTalkTokenSource source = new CachingDingTalkTokenSource(client, MARGIN, clock);

        assertThatThrownBy(source::token)
                .isInstanceOf(DingTalkTokenException.class)
                .hasMessageContaining("safety margin")
                .hasMessageNotContaining("short-lived-token");
    }

    @Test
    void doesNotCacheTokenRejectedBySafetyMargin() {
        DingTalkAccessToken shortLived = new DingTalkAccessToken(
                "short-lived-token", NOW.plusSeconds(5));
        FixedTokenClient client = new FixedTokenClient(shortLived);
        CachingDingTalkTokenSource source = new CachingDingTalkTokenSource(client, MARGIN, clock);

        assertThatThrownBy(source::token).isInstanceOf(DingTalkTokenException.class);
        assertThatThrownBy(source::token).isInstanceOf(DingTalkTokenException.class);

        assertThat(client.fetches()).isEqualTo(2);
    }

    @Test
    void rejectsNegativeSafetyMargin() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CachingDingTalkTokenSource(
                        new FixedTokenClient(new DingTalkAccessToken("token", NOW)), Duration.ofSeconds(-1), clock))
                .withMessageContaining("safetyMargin");
    }

    @Test
    void rejectsMissingSafetyMargin() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CachingDingTalkTokenSource(
                        new FixedTokenClient(new DingTalkAccessToken("token", NOW)), null, clock))
                .withMessageContaining("safetyMargin");
    }

    private static final class RefreshingTokenClient implements DingTalkOAuthTokenClient {

        private final MutableClock clock;
        private final Duration lifetime;
        private int fetches;

        private RefreshingTokenClient(MutableClock clock, Duration lifetime) {
            this.clock = clock;
            this.lifetime = lifetime;
        }

        @Override
        public DingTalkAccessToken fetch() {
            fetches++;
            return new DingTalkAccessToken("token-" + fetches, clock.instant().plus(lifetime));
        }

        int fetches() {
            return fetches;
        }
    }

    private static final class FixedTokenClient implements DingTalkOAuthTokenClient {

        private final DingTalkAccessToken token;
        private int fetches;

        private FixedTokenClient(DingTalkAccessToken token) {
            this.token = token;
        }

        @Override
        public DingTalkAccessToken fetch() {
            fetches++;
            return token;
        }

        int fetches() {
            return fetches;
        }
    }
}