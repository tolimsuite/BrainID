package cn.tolim.brainid.communal.data.eventsourcing.organization;

public final class OrganizationEvents {

    public static final String AGGREGATE_TYPE = "organization";

    public static final String PROJECTION_NAME = "organization-read-model";

    public static final String ORGANIZATION_CREATED = "ORGANIZATION_CREATED";

    public static final String ORGANIZATION_UPDATED = "ORGANIZATION_UPDATED";

    public static final String ORGANIZATION_DELETED = "ORGANIZATION_DELETED";

    public static final String ORGANIZATION_ORG_PATH_CHANGED = "ORGANIZATION_ORG_PATH_CHANGED";

    public static final String ORGANIZATION_IMPORTED = "ORGANIZATION_IMPORTED";

    private OrganizationEvents() {
    }
}