package cn.tolim.brainid.communal.data.authorization;

import java.time.Instant;

public record PolicyModel(
        String id,
        String instId,
        String name,
        String modelText,
        int status,
        boolean isDefault,
        String createdBy,
        Instant createdDate,
        String modifiedBy,
        Instant modifiedDate) {

    public static final int STATUS_ENABLED = 1;
}