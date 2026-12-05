package cn.tolim.brainid.communal.protocol.oauth20.par;

import java.time.Instant;
import java.util.Map;

public record ParEntry(
        String id,
        String instId,
        String clientId,
        String requestUri,
        Map<String, String> parameters,
        Instant expiresAt,
        boolean consumed,
        Instant createdDate) {
}