package cn.tolim.brainid.communal.data.eventsourcing.policy;

import cn.tolim.brainid.communal.data.authorization.PolicyRule;

import java.util.LinkedHashMap;
import java.util.Map;

public record PolicyState(
        String id,
        String ptype,
        String v0,
        String v1,
        String v2,
        String v3,
        String v4,
        String v5,
        String conditionExpr,
        String createdBy) {

    public static PolicyState from(PolicyRule rule) {
        return new PolicyState(rule.id(), rule.ptype(), rule.v0(), rule.v1(), rule.v2(), rule.v3(),
                rule.v4(), rule.v5(), rule.conditionExpr(), rule.createdBy());
    }

    public static PolicyState fromPayload(Map<String, Object> payload) {
        return new PolicyState(text(payload, "id"), text(payload, "ptype"),
                text(payload, "v0"), text(payload, "v1"), text(payload, "v2"),
                text(payload, "v3"), text(payload, "v4"), text(payload, "v5"),
                text(payload, "conditionExpr"), text(payload, "createdBy"));
    }

    public Map<String, Object> toPayload() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", id);
        payload.put("ptype", ptype);
        payload.put("v0", v0);
        payload.put("v1", v1);
        payload.put("v2", v2);
        payload.put("v3", v3);
        payload.put("v4", v4);
        payload.put("v5", v5);
        payload.put("conditionExpr", conditionExpr);
        payload.put("createdBy", createdBy);
        return payload;
    }

    private static String text(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        return value == null ? null : value.toString();
    }
}