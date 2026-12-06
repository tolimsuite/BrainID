package cn.tolim.brainid.communal.data.radius;

import java.time.Instant;

public record RadiusAccountingRecord(
        String id,
        String instId,
        String sessionId,
        String username,
        String nasIp,
        int nasPort,
        String status,
        long inputOctets,
        long outputOctets,
        long sessionTime,
        Instant eventTime,
        Instant createdDate) {
}