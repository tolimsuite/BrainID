package cn.tolim.brainid.communal.protocol.oauth20.assertion;

import java.time.Instant;

public record OAuthClientKey(
        String id,
        String instId,
        String clientId,
        String kid,
        String alg,
        String publicKey,
        OAuthClientKeyStatus status,
        Instant createdDate,
        Instant modifiedDate) {
}