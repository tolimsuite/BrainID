package cn.tolim.brainid.communal.data.authz.decision;

public record DataDecision(
        boolean allowed,
        DecisionReason reason,
        DataObligation obligation) {

    public DataDecision {
        if (!allowed && reason == null) {
            throw new IllegalArgumentException("reason must not be null when allowed is false");
        }
    }
}
