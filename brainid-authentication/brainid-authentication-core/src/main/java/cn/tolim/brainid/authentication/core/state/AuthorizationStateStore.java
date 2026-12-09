package cn.tolim.brainid.authentication.core.state;

import java.time.Duration;
import java.util.Optional;
import java.util.function.Supplier;

import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.crypto.digest.Digests;
import cn.tolim.brainid.communal.crypto.random.RandomTokens;

public class AuthorizationStateStore {

    private static final int KEY_VERSION = 1;
    private static final int STATE_BYTES = 32;

    private final Cache cache;
    private final Digests digests;
    private final RandomTokens randomTokens;
    private final Duration ttl;
    private final String stateKeyName;
    private final Supplier<RuntimeException> invalidState;

    public AuthorizationStateStore(
            Cache cache,
            Digests digests,
            RandomTokens randomTokens,
            Duration ttl,
            String stateKeyName,
            Supplier<RuntimeException> invalidState) {
        this.cache = cache;
        this.digests = digests;
        this.randomTokens = randomTokens;
        this.ttl = ttl;
        this.stateKeyName = stateKeyName;
        this.invalidState = invalidState;
    }

    public String issue(String redirectUri) {
        requireRedirectUri(redirectUri);
        String state = randomTokens.base64Url(STATE_BYTES);
        cache.put(keyFor(state), redirectUri, ttl);
        return state;
    }

    public void consume(String state, String redirectUri) {
        requireRedirectUri(redirectUri);
        if (state == null || state.isBlank()) {
            throw invalidState.get();
        }
        Optional<String> issuedRedirectUri = cache.getAndDelete(keyFor(state), String.class);
        if (issuedRedirectUri.isEmpty() || !issuedRedirectUri.get().equals(redirectUri)) {
            throw invalidState.get();
        }
    }

    // the digest keeps raw state values out of cache keys; the version token lets the stored shape evolve
    public CacheKey keyFor(String state) {
        return CacheKey.versioned(
                KEY_VERSION, "authentication", stateKeyName, digests.sha256Hex(state));
    }

    private static void requireRedirectUri(String redirectUri) {
        if (redirectUri == null || redirectUri.isBlank()) {
            throw new IllegalArgumentException("redirectUri must not be blank");
        }
    }
}