package cn.tolim.brainid.communal.data.idm.privacy;

import java.time.Instant;

public record GdprRequest(
        String id,
        String instId,
        String userId,
        String username,
        GdprRequestType type,
        GdprRequestStatus status,
        Instant requestedDate,
        Instant completedDate,
        String detail) {
}