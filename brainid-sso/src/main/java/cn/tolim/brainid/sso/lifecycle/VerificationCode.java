package cn.tolim.brainid.sso.lifecycle;

import java.time.Instant;

public record VerificationCode(
        String id,
        String instId,
        String userId,
        VerificationChannel type,
        String destination,
        String codeHash,
        String purpose,
        Instant expires,
        boolean consumed,
        int attempts,
        Instant createdDate) {
}