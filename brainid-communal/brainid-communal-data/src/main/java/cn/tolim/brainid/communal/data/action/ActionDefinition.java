package cn.tolim.brainid.communal.data.action;

import java.time.Instant;

public record ActionDefinition(
        String id,
        String instId,
        String appId,
        String name,
        String hookType,
        String expression,
        boolean enabled,
        int sortIndex,
        String endpoint,
        String secret,
        String createdBy,
        Instant createdDate) {

    public static final String HOOK_CLAIM_MAP = "CLAIM_MAP";

    public static final String HOOK_HTTP_PRE_TOKEN = "HTTP_PRE_TOKEN";

    public boolean appliesTo(String requestedAppId) {
        return appId == null || appId.equals(requestedAppId);
    }

    public boolean hasSecret() {
        return secret != null && !secret.isBlank();
    }
}