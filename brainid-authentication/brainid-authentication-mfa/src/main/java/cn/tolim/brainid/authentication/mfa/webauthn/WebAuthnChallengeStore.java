package cn.tolim.brainid.authentication.mfa.webauthn;

import java.util.Locale;
import java.util.Optional;

import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.crypto.digest.Digests;
import cn.tolim.brainid.communal.crypto.random.RandomTokens;

public final class WebAuthnChallengeStore {

    private static final int KEY_VERSION = 1;
    private static final int CHALLENGE_BYTES = 32;

    private final Cache cache;
    private final Digests digests;
    private final RandomTokens randomTokens;
    private final WebAuthnSettings settings;

    public WebAuthnChallengeStore(
            Cache cache, Digests digests, RandomTokens randomTokens, WebAuthnSettings settings) {
        this.cache = cache;
        this.digests = digests;
        this.randomTokens = randomTokens;
        this.settings = settings;
    }

    public String issue(long accountId, WebAuthnCeremony ceremony) {
        requireAccountId(accountId);
        String challenge = randomTokens.base64Url(CHALLENGE_BYTES);
        cache.put(keyFor(accountId, ceremony), challenge, settings.challengeTtl());
        return challenge;
    }

    public Optional<String> consume(long accountId, WebAuthnCeremony ceremony) {
        requireAccountId(accountId);
        return cache.getAndDelete(keyFor(accountId, ceremony), String.class);
    }

    // the digest keeps account identifiers out of cache keys while still binding the challenge to the account
    CacheKey keyFor(long accountId, WebAuthnCeremony ceremony) {
        String binding = accountId + ":" + ceremony.name().toLowerCase(Locale.ROOT);
        return CacheKey.versioned(KEY_VERSION, "mfa", "webauthn_challenge", digests.sha256Hex(binding));
    }

    private static void requireAccountId(long accountId) {
        if (accountId <= 0) {
            throw new IllegalArgumentException("accountId must be positive but was " + accountId);
        }
    }
}