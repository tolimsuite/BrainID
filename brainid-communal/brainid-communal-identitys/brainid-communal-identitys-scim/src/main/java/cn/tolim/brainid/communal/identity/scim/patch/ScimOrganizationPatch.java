package cn.tolim.brainid.communal.identity.scim.patch;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.identity.scim.resources.ScimOrganization;

final class ScimOrganizationPatch {

    private static final String NAME = "name";
    private static final String DISPLAY_NAME = "displayName";
    private static final String ACTIVE = "active";
    private static final String STATUS = "status";
    private static final String PARENT = "parent";
    private static final String PARENT_ID = "parentId";

    private ScimOrganizationPatch() {
    }

    static void apply(ScimOrganization organization, ScimPatch patch) {
        for (ScimPatch.Operation operation : patch.normalized()) {
            ScimPatchPath path = ScimPatchPath.parse(operation.path());
            if (path.filtered() || path.hasSubAttribute()) {
                throw ScimPatchException.invalidPath(operation.path());
            }
            switch (path.attribute()) {
                case NAME, DISPLAY_NAME -> applyName(organization, operation);
                case ACTIVE -> applyActive(organization, operation);
                case STATUS -> applyStatus(organization, operation);
                case PARENT, PARENT_ID -> applyParent(organization, operation);
                case "externalId" -> organization.setExternalId(
                        operation.operation() == ScimPatch.PatchOp.REMOVE
                                ? null : ScimPatchValues.text(operation));
                default -> throw ScimPatchException.invalidPath(operation.path());
            }
        }
    }

    private static void applyName(ScimOrganization organization,
                                  ScimPatch.Operation operation) {
        String name = operation.operation() == ScimPatch.PatchOp.REMOVE
                ? null : ScimPatchValues.text(operation);
        organization.setName(name);
        organization.setDisplayName(name);
    }

    private static void applyActive(ScimOrganization organization,
                                    ScimPatch.Operation operation) {
        boolean active = operation.operation() == ScimPatch.PatchOp.REMOVE
                || ScimPatchValues.bool(operation);
        organization.setActive(active);
        organization.setStatus(active ? ConstsStatus.ACTIVE : ConstsStatus.INACTIVE);
    }

    private static void applyStatus(ScimOrganization organization,
                                    ScimPatch.Operation operation) {
        if (operation.operation() == ScimPatch.PatchOp.REMOVE) {
            throw ScimPatchException.invalidPath(operation.path());
        }
        int status = ScimPatchValues.status(operation);
        organization.setStatus(status);
        organization.setActive(status == ConstsStatus.ACTIVE);
    }

    private static void applyParent(ScimOrganization organization,
                                    ScimPatch.Operation operation) {
        String parentId = operation.operation() == ScimPatch.PatchOp.REMOVE
                ? null : ScimPatchValues.text(operation);
        organization.setParentId(parentId);
        organization.setParent(parentId);
    }
}