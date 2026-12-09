package cn.tolim.brainid.mgt.openplatform.web;

import java.time.Instant;
import java.util.List;

public record AuthorizationRecordItem(
        String id,
        String applicationId,
        String applicationName,
        String clientCode,
        String principalId,
        String principalName,
        String grantType,
        List<String> scopes,
        String accessTokenType,
        Instant issuedAt,
        Instant accessExpiresAt,
        Instant refreshExpiresAt,
        String status) {
}