package cn.tolim.brainid.communal.protocol.oauth20.ciba;

import cn.tolim.brainid.communal.protocol.oauth20.common.AuthorizationState;

import java.time.Instant;

public record CibaRequest(
        String id,
        String instId,
        String clientId,
        String authReqId,
        String userId,
        String scope,
        String bindingMessage,
        AuthorizationState status,
        int intervalSeconds,
        Instant expiresAt,
        Instant lastPoll,
        Instant createdDate) {
}