package cn.tolim.brainid.core.lifecycle.domain;

import java.time.Instant;

public record AccountToken(
        long id,
        long accountId,
        TokenPurpose purpose,
        String tokenHash,
        Instant expiresAt,
        Instant usedAt,
        int version,
        Instant createdAt) {

    public TokenStatus statusAt(Instant now) {
        if (usedAt != null) {
            return TokenStatus.USED;
        }
        return expiresAt.isAfter(now) ? TokenStatus.ACTIVE : TokenStatus.EXPIRED;
    }
}