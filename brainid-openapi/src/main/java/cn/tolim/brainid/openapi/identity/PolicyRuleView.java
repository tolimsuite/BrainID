package cn.tolim.brainid.openapi.identity;

import java.time.Instant;

public record PolicyRuleView(
        String id,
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
}