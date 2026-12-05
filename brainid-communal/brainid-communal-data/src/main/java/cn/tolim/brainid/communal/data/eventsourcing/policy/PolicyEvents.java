package cn.tolim.brainid.communal.data.eventsourcing.policy;

public final class PolicyEvents {

    public static final String AGGREGATE_TYPE = "policy";

    public static final String PROJECTION_NAME = "policy-read-model";

    public static final String POLICY_ADDED = "POLICY_ADDED";

    public static final String POLICY_DELETED = "POLICY_DELETED";

    public static final String POLICY_IMPORTED = "POLICY_IMPORTED";

    private PolicyEvents() {
    }
}