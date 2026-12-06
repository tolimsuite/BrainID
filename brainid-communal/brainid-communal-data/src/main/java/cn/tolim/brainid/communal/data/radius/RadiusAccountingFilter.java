package cn.tolim.brainid.communal.data.radius;

import java.time.Instant;

public record RadiusAccountingFilter(
        String sessionId,
        String username,
        String nasIp,
        String status,
        Instant from,
        Instant to) {
}