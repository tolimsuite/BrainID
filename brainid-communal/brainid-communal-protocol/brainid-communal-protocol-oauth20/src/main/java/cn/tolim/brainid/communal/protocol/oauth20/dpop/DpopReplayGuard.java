package cn.tolim.brainid.communal.protocol.oauth20.dpop;

import java.time.Instant;

public interface DpopReplayGuard {

    boolean register(String jti, Instant issuedAt);
}