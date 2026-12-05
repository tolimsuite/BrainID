package cn.tolim.brainid.communal.identity.scim.patch;

import cn.tolim.brainid.communal.identity.scim.resources.ScimGroup;
import cn.tolim.brainid.communal.identity.scim.resources.ScimOrganization;
import cn.tolim.brainid.communal.identity.scim.resources.ScimUser;

public final class ScimPatchApplier {

    private ScimPatchApplier() {
    }

    public static ScimUser apply(ScimUser user, ScimPatch patch) {
        ScimUserPatch.apply(user, patch);
        return user;
    }

    public static ScimGroup apply(ScimGroup group, ScimPatch patch) {
        ScimGroupPatch.apply(group, patch);
        return group;
    }

    public static ScimOrganization apply(ScimOrganization organization, ScimPatch patch) {
        ScimOrganizationPatch.apply(organization, patch);
        return organization;
    }
}