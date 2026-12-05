package cn.tolim.brainid.communal.data.risk;

import cn.tolim.brainid.communal.core.error.ValidationException;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

@Service
public class QuotaServiceImpl implements QuotaService {

    private static final String QUOTA_KEY_PREFIX = "brainid:quota:";
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyyMM");
    private static final Duration CACHE_TTL = Duration.ofSeconds(30);

    private final QuotaStore quotaStore;
    private final RateLimiter rateLimiter;
    private final Clock clock;
    private final Cache<String, Optional<Quota>> enabledQuotas = Caffeine.newBuilder()
            .expireAfterWrite(CACHE_TTL)
            .build();

    @Autowired
    public QuotaServiceImpl(QuotaStore quotaStore, RateLimiter rateLimiter) {
        this(quotaStore, rateLimiter, Clock.systemUTC());
    }

    QuotaServiceImpl(QuotaStore quotaStore, RateLimiter rateLimiter, Clock clock) {
        this.quotaStore = quotaStore;
        this.rateLimiter = rateLimiter;
        this.clock = clock;
    }

    @Override
    public void check(String instId, String quotaKey, long increment) {
        if (increment < 0) {
            throw new IllegalArgumentException(
                    "A quota increment must not be negative but was " + increment);
        }
        Optional<Quota> enabled = enabledQuotas.get(
                instId + "|" + quotaKey,
                key -> quotaStore.findEnabled(instId, quotaKey));
        if (enabled.isEmpty()) {
            return;
        }
        Quota quota = enabled.get();
        ZonedDateTime now = ZonedDateTime.now(clock);
        String month = now.format(MONTH_FORMAT);
        int secondsToNextMonth = secondsToNextMonth(now);
        long used = rateLimiter.increment(
                QUOTA_KEY_PREFIX + instId + ":" + quotaKey + ":" + month, increment,
                secondsToNextMonth);
        if (used > quota.maxValue()) {
            // Exhausting a domain quota is reported as QUOTA_EXCEEDED (400), not as the HTTP 429
            // that the request rate limiter uses; the two limits stay distinguishable for clients.
            throw new ValidationException("QUOTA_EXCEEDED",
                    "Quota " + quotaKey + " is exceeded for " + month);
        }
    }

    private static int secondsToNextMonth(ZonedDateTime now) {
        ZonedDateTime nextMonth = now.withDayOfMonth(1).plusMonths(1)
                .truncatedTo(ChronoUnit.DAYS);
        long seconds = Duration.between(now, nextMonth).getSeconds();
        return (int) Math.max(seconds, 1L);
    }
}