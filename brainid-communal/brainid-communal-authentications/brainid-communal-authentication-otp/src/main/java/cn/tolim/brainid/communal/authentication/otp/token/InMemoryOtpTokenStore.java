package cn.tolim.brainid.communal.authentication.otp.token;

import cn.tolim.brainid.communal.authentication.otp.OneTimePassword;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class InMemoryOtpTokenStore extends AbstractOtpTokenStore {
    protected static final Cache<String, OneTimePassword> optTokenStore =
            Caffeine.newBuilder()
                    .expireAfterWrite(5, TimeUnit.MINUTES)
                    .build();
    protected static final Cache<String, AtomicInteger> attemptCounter =
            Caffeine.newBuilder()
                    .expireAfterWrite(ATTEMPT_WINDOW_SECONDS, TimeUnit.SECONDS)
                    .build();
    private static final Logger logger = LoggerFactory.getLogger(InMemoryOtpTokenStore.class);

    public InMemoryOtpTokenStore() {

    }

    @Override
    public void store(UserInfo userInfo, String token, String receiver, String type) {
        String key = codeKey(userInfo, type);
        // A freshly issued code must not inherit the failure counter of a previous code.
        attemptCounter.invalidate(key);
        optTokenStore.put(key, createOtp(userInfo, token, receiver, type));
    }

    @Override
    public boolean validate(UserInfo userInfo, String token, String type, int interval) {
        String key = codeKey(userInfo, type);
        AtomicInteger attempts = attemptCounter.getIfPresent(key);
        if (attempts != null && attempts.get() >= MAX_ATTEMPTS) {
            logger.debug("otp for {} is locked after {} failed attempts", type, MAX_ATTEMPTS);
            optTokenStore.invalidate(key);
            return false;
        }
        OneTimePassword otp = optTokenStore.getIfPresent(key);
        if (otp == null || !isFresh(otp, interval) || !matches(otp.getToken(), token)) {
            recordFailure(key);
            return false;
        }
        if (optTokenStore.asMap().remove(key, otp)) {
            attemptCounter.invalidate(key);
            return true;
        }
        recordFailure(key);
        return false;
    }

    @Override
    public void invalidateAll(UserInfo userInfo) {
        for (String type : KNOWN_TYPES) {
            String key = codeKey(userInfo, type);
            optTokenStore.invalidate(key);
            attemptCounter.invalidate(key);
        }
    }

    private void recordFailure(String key) {
        AtomicInteger counter = attemptCounter.get(key, ignored -> new AtomicInteger());
        int failures = counter.incrementAndGet();
        logger.debug("otp validation failed {} time(s)", failures);
        if (failures >= MAX_ATTEMPTS) {
            optTokenStore.invalidate(key);
        }
    }
}
