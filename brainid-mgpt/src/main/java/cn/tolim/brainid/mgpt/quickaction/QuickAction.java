package cn.tolim.brainid.mgpt.quickaction;

import java.time.Instant;

public record QuickAction(
        String id,
        String instId,
        String userId,
        String label,
        String description,
        String icon,
        String target,
        QuickActionType type,
        int sortIndex,
        String createdBy,
        Instant createdDate,
        String modifiedBy,
        Instant modifiedDate) {
}