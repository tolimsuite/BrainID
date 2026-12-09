package cn.tolim.brainid.mgt.integration.records.web;

import java.time.Instant;

public record BindingRecordItem(
        String id,
        String accountId,
        String loginName,
        String displayName,
        String provider,
        String externalId,
        Instant boundAt,
        Instant updatedAt) {
}