package cn.tolim.brainid.communal.data.permissions;

import cn.tolim.brainid.communal.data.permissions.entity.Roles;

import java.util.ArrayList;
import java.util.List;

public final class RoleTree {

    public static final int MAX_DEPTH = 8;

    private RoleTree() {
    }

    public static String rootPath(String roleId) {
        return "/" + roleId + "/";
    }

    public static String childPath(String parentPath, String roleId) {
        return parentPath + roleId + "/";
    }

    public static String currentPath(Roles role) {
        String codePath = role.getCodePath();
        // Roles created before the inheritance patch have no stored path, so their own id stands in.
        return codePath == null || codePath.isBlank() ? rootPath(role.getId()) : codePath;
    }

    public static boolean isSelfOrDescendant(Roles candidate, Roles role) {
        return candidate.getId().equals(role.getId())
                || currentPath(candidate).startsWith(currentPath(role));
    }

    public static List<String> chainIds(String codePath) {
        List<String> ids = new ArrayList<>();
        for (String segment : codePath.split("/")) {
            if (!segment.isBlank()) {
                ids.add(segment);
            }
        }
        return ids;
    }

    public static List<String> ancestorIds(String codePath) {
        List<String> ids = chainIds(codePath);
        return ids.size() < 2 ? List.of() : List.copyOf(ids.subList(0, ids.size() - 1));
    }

    public static int depth(String codePath) {
        return chainIds(codePath).size();
    }
}