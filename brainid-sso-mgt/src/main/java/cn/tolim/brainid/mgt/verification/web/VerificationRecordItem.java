package cn.tolim.brainid.mgt.verification.web;

import java.time.Instant;

public record VerificationRecordItem(
        String id,
        Instant sentAt,
        String channel,
        String sendProvider,
        String business,
        String recipient,
        String code,
        String message,
        String status,
        int attempts,
        Instant verifiedAt,
        String requestIp) {
}