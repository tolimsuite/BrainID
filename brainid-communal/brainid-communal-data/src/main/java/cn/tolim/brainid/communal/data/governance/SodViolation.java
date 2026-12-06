package cn.tolim.brainid.communal.data.governance;

public record SodViolation(String ruleId, String ruleName, SodSeverity severity,
                           String userId, String username, String displayName,
                           String roleA, String roleB) {
}