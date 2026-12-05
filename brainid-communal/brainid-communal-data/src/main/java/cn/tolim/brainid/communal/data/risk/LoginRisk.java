package cn.tolim.brainid.communal.data.risk;

import java.time.Instant;

public record LoginRisk(
        String id,
        String instId,
        String userId,
        String username,
        String ip,
        int score,
        RiskLevel level,
        String factors,
        Instant createdDate) {
}