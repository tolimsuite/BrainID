package cn.tolim.brainid.communal.protocol.oauth20.device;

import cn.tolim.brainid.communal.protocol.oauth20.common.AuthorizationState;

import java.time.Instant;

public record DeviceCode(
        String id,
        String instId,
        String clientId,
        String deviceCodeHash,
        String userCodeHash,
        String scope,
        String userId,
        AuthorizationState status,
        int intervalSeconds,
        Instant expiresAt,
        Instant lastPoll,
        Instant createdDate) {
}