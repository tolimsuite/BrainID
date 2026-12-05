package cn.tolim.brainid.communal.identity.scim.patch;

import cn.tolim.brainid.communal.identity.scim.resources.ScimGroup;
import cn.tolim.brainid.communal.identity.scim.resources.ScimMemberRef;
import tools.jackson.databind.JsonNode;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class ScimGroupPatch {

    private static final String DISPLAY_NAME = "displayName";
    private static final String MEMBERS = "members";

    private ScimGroupPatch() {
    }

    static void apply(ScimGroup group, ScimPatch patch) {
        for (ScimPatch.Operation operation : patch.normalized()) {
            ScimPatchPath path = ScimPatchPath.parse(operation.path());
            switch (path.attribute()) {
                case DISPLAY_NAME -> applyDisplayName(group, path, operation);
                case MEMBERS -> applyMembers(group, path, operation);
                default -> throw ScimPatchException.invalidPath(operation.path());
            }
        }
    }

    private static void applyDisplayName(ScimGroup group, ScimPatchPath path,
                                         ScimPatch.Operation operation) {
        if (path.hasSubAttribute() || path.filtered()) {
            throw ScimPatchException.invalidPath(operation.path());
        }
        group.setDisplayName(operation.operation() == ScimPatch.PatchOp.REMOVE
                ? null : ScimPatchValues.text(operation));
    }

    private static void applyMembers(ScimGroup group, ScimPatchPath path,
                                     ScimPatch.Operation operation) {
        Map<String, ScimMemberRef> members = members(group.getMembers());
        if (path.filtered()) {
            applyFilteredMember(members, path, operation);
        } else if (path.hasSubAttribute()) {
            throw ScimPatchException.invalidPath(operation.path());
        } else {
            switch (operation.operation()) {
                case ADD -> addMembers(members, operation);
                case REPLACE -> {
                    members.clear();
                    addMembers(members, operation);
                }
                case REMOVE -> removeMembers(members, operation);
            }
        }
        group.setMembers(members.isEmpty() ? null : new LinkedHashSet<>(members.values()));
    }

    private static void applyFilteredMember(Map<String, ScimMemberRef> members, ScimPatchPath path,
                                            ScimPatch.Operation operation) {
        if (!"value".equals(path.filterAttribute())) {
            throw ScimPatchException.invalidPath(operation.path());
        }
        if (path.hasSubAttribute() && !"display".equals(path.subAttribute())) {
            throw ScimPatchException.invalidPath(operation.path());
        }
        String memberId = path.filterValue();
        ScimMemberRef current = members.get(memberId);
        switch (operation.operation()) {
            case REMOVE -> members.remove(memberId);
            case REPLACE -> {
                if (current == null) {
                    throw ScimPatchException.invalidValue(
                            "The group member does not exist: " + memberId);
                }
                if (operation.value() == null) {
                    throw ScimPatchException.invalidValue(
                            "A value is required to replace group member " + memberId);
                }
                String display = displayName(operation.value(), current.getDisplay());
                members.put(memberId, new ScimMemberRef(display, memberId));
            }
            case ADD -> throw ScimPatchException.invalidPath(operation.path());
        }
    }

    private static void addMembers(Map<String, ScimMemberRef> members,
                                   ScimPatch.Operation operation) {
        for (JsonNode node : ScimPatchValues.nodes(operation)) {
            String memberId = ScimPatchValues.memberValue(node, MEMBERS);
            members.put(memberId, new ScimMemberRef(displayName(node, memberId), memberId));
        }
    }

    private static void removeMembers(Map<String, ScimMemberRef> members,
                                      ScimPatch.Operation operation) {
        if (operation.value() == null) {
            members.clear();
            return;
        }
        for (JsonNode node : ScimPatchValues.nodes(operation)) {
            members.remove(ScimPatchValues.memberValue(node, MEMBERS));
        }
    }

    private static String displayName(JsonNode node, String fallback) {
        if (node == null || node.isString()) {
            return fallback;
        }
        String display = ScimPatchValues.optionalText(node, "display");
        return display == null ? fallback : display;
    }

    private static Map<String, ScimMemberRef> members(Set<ScimMemberRef> current) {
        Map<String, ScimMemberRef> members = new LinkedHashMap<>();
        if (current == null) {
            return members;
        }
        List<ScimMemberRef> copy = List.copyOf(current);
        for (ScimMemberRef member : copy) {
            members.put(member.getValue(), member);
        }
        return members;
    }
}