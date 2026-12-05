package cn.tolim.brainid.communal.data.lifecycle;

import java.time.Instant;

public record Invitation(
        String id,
        String instId,
        String orgId,
        String email,
        String tokenHash,
        InvitationStatus status,
        Instant expires,
        String invitedBy,
        Instant createdDate,
        Instant acceptedDate) {
}