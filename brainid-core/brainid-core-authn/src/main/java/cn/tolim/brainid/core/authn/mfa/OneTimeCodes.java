package cn.tolim.brainid.core.authn.mfa;

import java.util.Locale;
import java.util.Optional;

import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.crypto.comparison.ConstantTime;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.crypto.digest.Digests;
import cn.tolim.brainid.communal.crypto.random.RandomTokens;

public final class OneTimeCodes {

    private static final int KEY_VERSION = 1;
    private static final int REJECTION_BOUND = 250;

    private final Cache cache;
    private final Digests digests;
    private final RandomTokens randomTokens;
    private final ConstantTime constantTime;
    private final VerificationCodePolicy policy;

    public OneTimeCodes(Cache cache, CryptoFacade cryptoFacade, VerificationCodePolicy policy) {
        this.cache = cache;
        this.digests = cryptoFacade.digests();
        this.randomTokens = cryptoFacade.randomTokens();
        this.constantTime = cryptoFacade.constantTime();
        this.policy = policy;
    }

    public String issue(String subject) {
        String normalized = normalize(subject);
        String code = generateCode();
        cache.put(key(normalized), digest(normalized, code), policy.ttl());
        return code;
    }

    public boolean verify(String subject, String code) {
        String normalized = normalize(subject);
        if (!hasCodeShape(code)) {
            return false;
        }
        Optional<String> stored = cache.getAndDelete(key(normalized), String.class);
        return stored.map(value -> constantTime.matches(value, digest(normalized, code))).orElse(false);
    }

    private static String normalize(String subject) {
        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("subject must not be blank");
        }
        return subject.strip().toLowerCase(Locale.ROOT);
    }

    private String digest(String normalizedSubject, String code) {
        return digests.sha256Hex(normalizedSubject + ":" + code);
    }

    private CacheKey key(String normalizedSubject) {
        return CacheKey.versioned(
                KEY_VERSION, "authn", "verification_code", digests.sha256Hex(normalizedSubject));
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