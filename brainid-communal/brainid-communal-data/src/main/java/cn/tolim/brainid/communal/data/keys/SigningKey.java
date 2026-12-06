package cn.tolim.brainid.communal.data.keys;

import java.time.Instant;

public record SigningKey(
        String id,
        String instId,
        String name,
        SigningKeyPurpose purpose,
        SigningKeyAlgorithm algorithm,
        String publicKey,
        String privateKeyCiphertext,
        SigningKeyStatus status,
        String createdBy,
        Instant createdDate,
        Instant activatedDate,
        Instant retiredDate) {
}