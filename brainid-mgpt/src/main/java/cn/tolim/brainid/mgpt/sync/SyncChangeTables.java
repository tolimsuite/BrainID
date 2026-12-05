package cn.tolim.brainid.mgpt.sync;

import cn.tolim.brainid.communal.data.syncclient.ScimResourceType;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

final class SyncChangeTables {

    static final String USERINFO = "brainid_userinfo";

    static final String ORGANIZATIONS = "brainid_organizations";

    static final String GROUPS = "brainid_groups";

    static final String GROUP_MEMBER = "brainid_group_member";

    static final String ORG_DOMAINS = "brainid_org_domains";

    static final String POLICY = "brainid_policy";

    private SyncChangeTables() {
    }

    static boolean affectsPolicy(String table) {
        return POLICY.equals(normalize(table));
    }

    static Set<ScimResourceType> scimResources(String table) {
        return switch (normalize(table)) {
            // an organization or domain change alters directory attributes carried by the user resource
            case USERINFO, ORGANIZATIONS, ORG_DOMAINS -> EnumSet.of(ScimResourceType.USERS);
            // group membership is embedded in both the group resource and the user resource
            case GROUPS, GROUP_MEMBER -> EnumSet.of(ScimResourceType.USERS, ScimResourceType.GROUPS);
            default -> EnumSet.noneOf(ScimResourceType.class);
        };
    }

    private static String normalize(String table) {
        return table == null ? "" : table.trim().toLowerCase(Locale.ROOT);
    }
}