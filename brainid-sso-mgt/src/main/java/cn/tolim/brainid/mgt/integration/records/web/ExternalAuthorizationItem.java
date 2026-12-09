package cn.tolim.brainid.mgt.integration.records.web;

import java.time.Instant;

public record ExternalAuthorizationItem(
        String id,
        Instant occurredAt,
        String accountId,
        String accountName,
        String provider,
        String outcome,
        String reason,
        String clientIp) {
}