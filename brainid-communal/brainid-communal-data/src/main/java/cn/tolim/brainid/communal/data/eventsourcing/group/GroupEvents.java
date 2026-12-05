package cn.tolim.brainid.communal.data.eventsourcing.group;

public final class GroupEvents {

    public static final String AGGREGATE_TYPE = "group";

    public static final String PROJECTION_NAME = "group-read-model";

    public static final String GROUP_CREATED = "GROUP_CREATED";

    public static final String GROUP_UPDATED = "GROUP_UPDATED";

    public static final String GROUP_DELETED = "GROUP_DELETED";

    public static final String GROUP_MEMBER_ADDED = "GROUP_MEMBER_ADDED";

    public static final String GROUP_MEMBER_REMOVED = "GROUP_MEMBER_REMOVED";

    public static final String GROUP_IMPORTED = "GROUP_IMPORTED";

    private GroupEvents() {
    }
}