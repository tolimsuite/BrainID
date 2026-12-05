package cn.tolim.brainid.mgpt.group;

import cn.tolim.brainid.communal.data.idm.entity.Groups;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class GroupTree {

    private GroupTree() {
    }

    public static String rootPath(String groupId) {
        return "/" + groupId + "/";
    }

    public static String childPath(String parentPath, String groupId) {
        return parentPath + groupId + "/";
    }

    public static String currentPath(Groups group) {
        String codePath = group.getCodePath();
        // Groups created before the hierarchy patch have no stored path, so their own id stands in.
        return codePath == null || codePath.isBlank() ? rootPath(group.getId()) : codePath;
    }

    public static boolean isSelfOrDescendant(Groups candidate, Groups group) {
        return candidate.getId().equals(group.getId())
                || currentPath(candidate).startsWith(currentPath(group));
    }

    public static List<GroupTreeNode> forest(List<Groups> groups) {
        Map<String, Groups> byId = new LinkedHashMap<>();
        for (Groups group : groups) {
            byId.put(group.getId(), group);
        }
        Map<String, List<String>> childrenIds = new LinkedHashMap<>();
        List<String> rootIds = new ArrayList<>();
        for (Groups group : groups) {
            String parentId = group.getParentId();
            // Missing parents and cycles surface as roots so no group silently leaves the forest.
            if (parentId == null || parentId.isBlank() || !byId.containsKey(parentId)
                    || inCycle(group, byId)) {
                rootIds.add(group.getId());
                continue;
            }
            childrenIds.computeIfAbsent(parentId, key -> new ArrayList<>()).add(group.getId());
        }
        return rootIds.stream()
                .map(id -> node(id, byId, childrenIds))
                .toList();
    }

    private static GroupTreeNode node(String id, Map<String, Groups> byId,
                                      Map<String, List<String>> childrenIds) {
        Groups group = byId.get(id);
        List<GroupTreeNode> children = childrenIds.getOrDefault(id, List.of()).stream()
                .map(childId -> node(childId, byId, childrenIds))
                .toList();
        return new GroupTreeNode(group.getId(), group.getGroupCode(), group.getGroupName(),
                group.getParentId(), children);
    }

    private static boolean inCycle(Groups group, Map<String, Groups> byId) {
        String ancestorId = group.getParentId();
        for (int depth = 0; depth < byId.size() && ancestorId != null; depth++) {
            if (ancestorId.equals(group.getId())) {
                return true;
            }
            Groups ancestor = byId.get(ancestorId);
            ancestorId = ancestor == null ? null : ancestor.getParentId();
        }
        return false;
    }
}