package cn.tolim.brainid.communal.protocol.oauth20.assertion;

import java.time.Instant;

public interface JwtReplayRepository {

    boolean register(String jti, String clientId, String instId, Instant now, Instant expiresAt);
}