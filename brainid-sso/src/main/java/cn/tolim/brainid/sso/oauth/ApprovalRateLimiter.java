package cn.tolim.brainid.sso.oauth;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.datasource.cache.contract.MomentaryService;
import org.springframework.stereotype.Component;

import java.io.Serializable;
import java.time.Duration;
import java.time.Instant;

@Component
public class ApprovalRateLimiter {

    private static final int MAX_LOOKUPS = 20;

    private static final Duration WINDOW = Duration.ofSeconds(60);

    private final MomentaryService momentaryService;

    public ApprovalRateLimiter(MomentaryService momentaryService) {
        this.momentaryService = momentaryService;
    }

    public void check(String sessionId, String action) {
        String key = "rate:" + action;
        Instant now = Instant.now();
        Window window = momentaryService.get(sessionId, key) instanceof Window current ? current : new Window(0, now);
        if (window.startedAt().plus(WINDOW).isBefore(now)) {
            window = new Window(0, now);
        }
        if (window.count() >= MAX_LOOKUPS) {
            throw new ValidationException("APPROVAL_RATE_LIMITED",
                    "Too many approval lookups; retry shortly");
        }
        momentaryService.put(sessionId, key, new Window(window.count() + 1, window.startedAt()));
    }

    record Window(int count, Instant startedAt) implements Serializable {
    }
}