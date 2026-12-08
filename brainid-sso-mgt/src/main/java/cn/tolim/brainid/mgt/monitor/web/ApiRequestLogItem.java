package cn.tolim.brainid.mgt.monitor.web;

import java.time.Instant;

public record ApiRequestLogItem(
        long id,
        Instant occurredAt,
        String method,
        String path,
        String requestBody,
        int status,
        String responseBody,
        long durationMs,
        String userId,
        String adminId,
        String clientIp,
        String country,
        String province,
        String city,
        String isp) {
}