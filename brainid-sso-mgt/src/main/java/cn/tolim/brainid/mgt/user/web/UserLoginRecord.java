package cn.tolim.brainid.mgt.user.web;

import java.time.Instant;

public record UserLoginRecord(
        Instant occurredAt,
        String eventCode,
        String method,
        String channel,
        String provider) {
}