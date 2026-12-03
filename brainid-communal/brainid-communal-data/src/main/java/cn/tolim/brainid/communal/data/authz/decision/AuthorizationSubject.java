package cn.tolim.brainid.communal.data.authz.decision;

public record AuthorizationSubject(
        String userId,
        String username,
        String displayName,
        String departmentId,
        String instId,
        boolean administrator,
        boolean enabled) {

    public AuthorizationSubject {
        if (userId == null) {
            throw new IllegalArgumentException("userId must not be null");
        }
        if (username == null) {
            throw new IllegalArgumentException("username must not be null");
        }
        if (instId == null) {
            throw new IllegalArgumentException("instId must not be null");
        }
    }
}
