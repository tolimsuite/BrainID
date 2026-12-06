package cn.tolim.brainid.communal.data.radius;

import java.time.Instant;

public record RadiusAccountingEvent(
        String sessionId,
        String username,
        String nasIp,
        int nasPort,
        String status,
        long inputOctets,
        long outputOctets,
        long sessionTime,
        Instant eventTime) {
}