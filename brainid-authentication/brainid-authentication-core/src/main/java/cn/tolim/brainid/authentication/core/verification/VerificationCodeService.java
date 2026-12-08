package cn.tolim.brainid.authentication.core.verification;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.crypto.comparison.ConstantTime;
import cn.tolim.brainid.communal.crypto.digest.Digests;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.crypto.random.RandomTokens;
import cn.tolim.brainid.core.authn.mfa.VerificationCodePolicy;

// login codes keep the digest-only storage of OneTimeCodes but add a bounded number of verification attempts
public final class VerificationCodeService {

    private static final int KEY_VERSION = 1;
    private static final int REJECTION_BOUND = 250;

    private final Cache cache;
    private final Digests digests;
    private final RandomTokens randomTokens;
    private final ConstantTime constantTime;
    private final Clock clock;
    private final VerificationCodePolicy policy;
    private final VerificationCodeProperties properties;

    public VerificationCodeService(
            Cache cache,
            CryptoFacade cryptoFacade,
            Clock clock,
            VerificationCodePolicy policy,
            VerificationCodeProperties properties) {
        this.cache = cache;
        this.digests = cryptoFacade.digests();
        this.randomTokens = cryptoFacade.randomTokens();
        this.constantTime = cryptoFacade.constantTime();
        this.clock = clock;
        this.policy = policy;
        this.properties = properties;
    }

    public String issue(CodeChannel channel, String normalizedSubject) {
        String code = generateCode();
        cache.put(
                key(channel, normalizedSubject),
                new VerificationCodeEntry(
                        digest(normalizedSubject, code), clock.instant().plus(policy.ttl()), 0),
                policy.ttl());
        return code;
    }

    public VerificationCodeOutcome verify(CodeChannel channel, String normalizedSubject, String code) {
        CacheKey key = key(channel, normalizedSubject);
        Optional<VerificationCodeEntry> stored = cache.getAndDelete(key, VerificationCodeEntry.class);
        if (stored.isEmpty()) {
            return VerificationCodeOutcome.ABSENT;
        }
        VerificationCodeEntry entry = stored.get();
        Instant now = clock.instant();
        Duration remaining = Duration.between(now, entry.expiresAt());
        if (remaining.toMillis() < 1) {
            return VerificationCodeOutcome.EXPIRED;
        }
        if (hasCodeShape(code) && constantTime.matches(entry.digest(), digest(normalizedSubject, code))) {
            return VerificationCodeOutcome.VERIFIED;
        }
        int failedAttempts = entry.failedAttempts() + 1;
        if (failedAttempts >= properties.maxAttempts()) {
            return VerificationCodeOutcome.ATTEMPTS_EXHAUSTED;
        }
        cache.put(key, new VerificationCodeEntry(entry.digest(), entry.expiresAt(), failedAttempts), remaining);
        return VerificationCodeOutcome.MISMATCH;
    }

    private CacheKey key(CodeChannel channel, String normalizedSubject) {
        return CacheKey.versioned(
                KEY_VERSION,
                "authentication",
                "login_code",
                channel.provider(),
                digests.sha256Hex(normalizedSubject));
    }

    private String digest(String normalizedSubject, String code) {
        return digests.sha256Hex(normalizedSubject + ":" + code);
    }

    private String generateCode() {
        int digits = policy.digits();
        char[] code = new char[digits];
        int filled = 0;
        while (filled < digits) {
            for (byte value : randomTokens.bytes(digits - filled)) {
                int candidate = value & 0xFF;
                if (candidate < REJECTION_BOUND) {
                    code[filled++] = (char) ('0' + candidate % 10);
                    if (filled == digits) {
                        break;
                    }
                }
            }
        }
        return new String(code);
    }

    private boolean hasCodeShape(String code) {
        if (code == null || code.length() != policy.digits()) {
            return false;
        }
        for (int index = 0; index < code.length(); index++) {
            if (code.charAt(index) < '0' || code.charAt(index) > '9') {
                return false;
            }
        }
        return true;
    }
}