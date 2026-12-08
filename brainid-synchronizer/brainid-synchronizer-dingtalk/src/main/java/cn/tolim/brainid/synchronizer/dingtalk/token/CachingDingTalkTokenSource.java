package cn.tolim.brainid.synchronizer.dingtalk.token;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkTokenException;

public final class CachingDingTalkTokenSource implements DingTalkTokenSource {

    private final DingTalkOAuthTokenClient client;
    private final Duration safetyMargin;
    private final Clock clock;
    private DingTalkAccessToken cached;

    public CachingDingTalkTokenSource(DingTalkOAuthTokenClient client, Duration safetyMargin, Clock clock) {
        if (safetyMargin == null || safetyMargin.isNegative()) {
            throw new IllegalArgumentException("safetyMargin must not be negative but was " + safetyMargin);
        }
        this.client = client;
        this.safetyMargin = safetyMargin;
        this.clock = clock;
    }

    @Override
    public synchronized DingTalkAccessToken token() {
        if (cached != null && clock.instant().isBefore(usableUntil(cached))) {
            return cached;
        }
        DingTalkAccessToken fetched = client.fetch();
        if (!clock.instant().isBefore(usableUntil(fetched))) {
            throw new DingTalkTokenException("dingtalk access token expires at " + fetched.expiresAt()
                    + " within the " + safetyMargin + " safety margin");
        }
        cached = fetched;
        return cached;
    }

    @Override
    public synchronized void invalidate(DingTalkAccessToken token) {
        if (token.equals(cached)) {
            cached = null;
        }
    }

    private Instant usableUntil(DingTalkAccessToken token) {
        return token.expiresAt().minus(safetyMargin);
    }
}