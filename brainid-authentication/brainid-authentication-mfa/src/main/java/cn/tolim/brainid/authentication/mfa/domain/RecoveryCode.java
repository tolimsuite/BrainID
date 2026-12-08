package cn.tolim.brainid.authentication.mfa.domain;

import java.time.Instant;

public record RecoveryCode(
        long id,
        long accountId,
        String codeHash,
        Instant usedAt,
        int version,
        Instant createdAt) {
}