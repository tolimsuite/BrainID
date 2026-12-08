package cn.tolim.brainid.core.authn.lockout;

import cn.tolim.brainid.core.authn.error.AccountLockedException;
import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.cache.key.CacheKey;

public final class LoginAttemptGuard {

    private static final int KEY_VERSION = 1;

    private final Cache cache;
    private final LockoutPolicy policy;

    public LoginAttemptGuard(Cache cache, LockoutPolicy policy) {
        this.cache = cache;
        this.policy = policy;
    }

    public long recordFailure(String accountId) {
        return cache.increment(key(accountId), 1, policy.window());
    }

    public long failures(String accountId) {
        return cache.get(key(accountId), Long.class).orElse(0L);
    }

    public boolean isLocked(String accountId) {
        return failures(accountId) >= policy.maxAttempts();
    }

    public void ensureNotLocked(String accountId) {
        if (isLocked(accountId)) {
            throw new AccountLockedException();
        }
    }

    public void clear(String accountId) {
        cache.delete(key(accountId));
    }

    private static CacheKey key(String accountId) {
        if (accountId == null || accountId.isBlank()) {
            throw new IllegalArgumentException("accountId must not be blank");
        }
        return CacheKey.versioned(KEY_VERSION, "authn", "login_failures", accountId);
    }
}