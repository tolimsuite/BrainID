package cn.tolim.brainid.sso.devicetrust;

import java.time.Instant;

public record TrustedDevice(
        String id,
        String instId,
        String userId,
        String deviceId,
        String name,
        String platform,
        TrustState trustState,
        Instant lastSeen,
        Instant createdDate,
        Instant revokedDate) {
}