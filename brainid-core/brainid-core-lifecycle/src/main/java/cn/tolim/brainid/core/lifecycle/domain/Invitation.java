package cn.tolim.brainid.core.lifecycle.domain;

import java.time.Instant;

public record Invitation(
        long id,
        long accountId,
        String email,
        String tokenHash,
        Instant expiresAt,
        Instant usedAt,
        InvitationStatus status,
        int version,
        Instant createdAt,
        Instant updatedAt) {

    public InvitationStatus statusAt(Instant now) {
        if (status == InvitationStatus.USED || usedAt != null) {
            return InvitationStatus.USED;
        }
        if (status == InvitationStatus.EXPIRED || !expiresAt.isAfter(now)) {
            return InvitationStatus.EXPIRED;
        }
        return InvitationStatus.ACTIVE;
    }
}