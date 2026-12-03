package cn.tolim.brainid.communal.data.authz.decision;

public record ApplicationAccessResult(
        boolean allowed,
        DecisionReason reason,
        AuthorizationApplication application) {

    public ApplicationAccessResult {
        if (application == null) {
            throw new IllegalArgumentException("application must not be null");
        }
        if (!allowed && reason == null) {
            throw new IllegalArgumentException("reason must not be null when allowed is false");
        }
    }
}
