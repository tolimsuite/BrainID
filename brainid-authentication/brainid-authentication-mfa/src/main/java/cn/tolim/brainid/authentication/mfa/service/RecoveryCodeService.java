package cn.tolim.brainid.authentication.mfa.service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import cn.tolim.brainid.communal.crypto.digest.Digests;
import cn.tolim.brainid.communal.crypto.random.RandomTokens;
import cn.tolim.brainid.authentication.mfa.repository.RecoveryCodeRepository;

public final class RecoveryCodeService {

    public static final int MIN_CODE_COUNT = 5;
    public static final int MAX_CODE_COUNT = 20;
    public static final int DEFAULT_CODE_COUNT = 10;

    private static final int CODE_BYTES = 8;

    private final RecoveryCodeRepository recoveryCodes;
    private final RandomTokens randomTokens;
    private final Digests digests;
    private final Clock clock;

    public RecoveryCodeService(
            RecoveryCodeRepository recoveryCodes, RandomTokens randomTokens, Digests digests, Clock clock) {
        this.recoveryCodes = recoveryCodes;
        this.randomTokens = randomTokens;
        this.digests = digests;
        this.clock = clock;
    }

    public List<String> generate(long accountId) {
        return generate(accountId, DEFAULT_CODE_COUNT);
    }

    // regeneration revokes every earlier code, and the returned values are the only copy of the new ones
    public List<String> generate(long accountId, int count) {
        requireAccountId(accountId);
        if (count < MIN_CODE_COUNT || count > MAX_CODE_COUNT) {
            throw new IllegalArgumentException(
                    "count must be between " + MIN_CODE_COUNT + " and " + MAX_CODE_COUNT + " but was " + count);
        }
        List<String> rawCodes = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            rawCodes.add(randomTokens.base64Url(CODE_BYTES));
        }
        recoveryCodes.deleteByAccountId(accountId);
        Instant now = clock.instant();
        for (String rawCode : rawCodes) {
            recoveryCodes.create(accountId, digests.sha256Hex(rawCode), now);
        }
        return List.copyOf(rawCodes);
    }

    public boolean consume(long accountId, String code) {
        requireAccountId(accountId);
        if (code == null || code.isBlank()) {
            return false;
        }
        return recoveryCodes.markUsed(accountId, digests.sha256Hex(code.strip()), clock.instant());
    }

    public long remaining(long accountId) {
        requireAccountId(accountId);
        return recoveryCodes.countUnused(accountId);
    }

    private static void requireAccountId(long accountId) {
        if (accountId <= 0) {
            throw new IllegalArgumentException("accountId must be positive but was " + accountId);
        }
    }
}