package cn.tolim.brainid.communal.data.machine;

import java.time.Instant;

public record PersonalAccessToken(
        String id,
        String instId,
        String userId,
        String name,
        String tokenPrefix,
        String tokenHash,
        String scopes,
        Instant expiresAt,
        Instant lastUsed,
        PersonalAccessTokenStatus status,
        Instant createdDate) {
}