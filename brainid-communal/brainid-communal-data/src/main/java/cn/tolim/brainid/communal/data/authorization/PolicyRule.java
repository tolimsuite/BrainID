package cn.tolim.brainid.communal.data.authorization;

import java.time.Instant;

public record PolicyRule(
        String id,
        String instId,
        String ptype,
        String v0,
        String v1,
        String v2,
        String v3,
        String v4,
        String v5,
        String conditionExpr,
        String createdBy,
        Instant createdDate) {

    public static final String TYPE_PERMISSION = "p";
    public static final String TYPE_GROUPING = "g";
    public static final String EFFECT_ALLOW = "allow";
    public static final String EFFECT_DENY = "deny";

    public boolean denyEffect() {
        return EFFECT_DENY.equalsIgnoreCase(v4);
    }

    public boolean conditional() {
        return conditionExpr != null && !conditionExpr.isBlank();
    }
}