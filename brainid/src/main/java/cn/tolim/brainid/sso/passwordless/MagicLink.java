package cn.tolim.brainid.sso.passwordless;

import java.time.Instant;

public record MagicLink(
        String id,
        String instId,
        String userId,
        String email,
        String tokenHash,
        Instant expiresAt,
        boolean used,
        Instant createdDate,
        Instant usedDate) {
}