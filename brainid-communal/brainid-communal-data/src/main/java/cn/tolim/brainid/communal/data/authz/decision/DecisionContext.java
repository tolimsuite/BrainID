package cn.tolim.brainid.communal.data.authz.decision;

public record DecisionContext(
        String appId,
        String instId,
        String userId,
        String username,
        String displayName,
        String departmentId,
        String sessionId,
        boolean administrator,
        boolean subjectEnabled) {

    public DecisionContext {
        if (appId == null) {
            throw new IllegalArgumentException("appId must not be null");
        }
        if (instId == null) {
            throw new IllegalArgumentException("instId must not be null");
        }
        if (userId == null) {
            throw new IllegalArgumentException("userId must not be null");
        }
    }
}
