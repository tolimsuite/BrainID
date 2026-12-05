package cn.tolim.brainid.communal.data.eventsourcing.user;

public final class UserEvents {

    public static final String AGGREGATE_TYPE = "user";

    public static final String PROJECTION_NAME = "user-read-model";

    public static final String USER_CREATED = "USER_CREATED";

    public static final String USER_UPDATED = "USER_UPDATED";

    public static final String USER_DELETED = "USER_DELETED";

    public static final String USER_STATUS_CHANGED = "USER_STATUS_CHANGED";

    public static final String USER_PASSWORD_CHANGED = "USER_PASSWORD_CHANGED";

    public static final String USER_AUTHN_TYPE_CHANGED = "USER_AUTHN_TYPE_CHANGED";

    public static final String USER_IMPORTED = "USER_IMPORTED";

    private UserEvents() {
    }
}