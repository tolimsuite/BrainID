package cn.tolim.brainid.communal.data.eventsourcing.group;

import cn.tolim.brainid.communal.data.idm.entity.Groups;

import java.util.LinkedHashMap;
import java.util.Map;

public record GroupState(
        String id,
        String groupCode,
        String groupName,
        String category,
        String parentId,
        String codePath,
        String orgIdsList,
        int status,
        String description) {

    public static GroupState from(Groups group) {
        return new GroupState(group.getId(), group.getGroupCode(), group.getGroupName(),
                group.getCategory(), group.getParentId(), group.getCodePath(),
                group.getOrgIdsList(), group.getStatus(), group.getDescription());
    }

    public static GroupState fromPayload(Map<String, Object> payload) {
        Object status = payload.get("status");
        return new GroupState(text(payload, "id"), text(payload, "groupCode"),
                text(payload, "groupName"), text(payload, "category"),
                text(payload, "parentId"), text(payload, "codepath"),
                text(payload, "orgIdsList"),
                status instanceof Number number ? number.intValue() : 0,
                text(payload, "description"));
    }

    public GroupState withCodePath(String newCodePath) {
        return new GroupState(id, groupCode, groupName, category, parentId, newCodePath,
                orgIdsList, status, description);
    }

    public Map<String, Object> toPayload() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", id);
        payload.put("groupCode", groupCode);
        payload.put("groupName", groupName);
        payload.put("category", category);
        payload.put("parentId", parentId);
        payload.put("codepath", codePath);
        payload.put("orgIdsList", orgIdsList);
        payload.put("status", status);
        payload.put("description", description);
        return payload;
    }

    private static String text(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        return value == null ? null : value.toString();
    }
}