package cn.tolim.brainid.mgt.user.web;

import java.time.Instant;
import java.util.List;

public record UserSummary(
        long id,
        String loginName,
        String displayName,
        String status,
        String source,
        String phone,
        String email,
        List<String> organizations,
        Instant createdAt,
        Instant lastLoginAt,
        long loginCount) {
}