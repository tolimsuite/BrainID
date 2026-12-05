package cn.tolim.brainid.communal.data.authorization;

public record PolicyDefinition(
        String ptype,
        String v0,
        String v1,
        String v2,
        String v3,
        String v4,
        String v5,
        String conditionExpr) {

    public static PolicyDefinition grouping(String subject, String role, String domain) {
        return new PolicyDefinition(PolicyRule.TYPE_GROUPING, subject, role, domain,
                "", null, null, null);
    }
}