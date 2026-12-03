package cn.tolim.brainid.communal.data.authz.decision;

public enum DecisionReason {
    APP_ACCESS_DENIED,
    APP_DISABLED,
    SUBJECT_DISABLED,
    NOT_GRANTED,
    SESSION_TERMINATED,
    DATA_POLICY_DENIED,
    DATA_SCOPE_NOT_GRANTED,
    CONDITION_UNMET
}
