package cn.tolim.brainid.mgt.user.service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import cn.tolim.brainid.mgt.organization.persistence.OrganizationEntity;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMapper;
import cn.tolim.brainid.mgt.user.persistence.UserAdminMapper;
import cn.tolim.brainid.mgt.user.persistence.UserAdminMapper.UserAccountRow;
import cn.tolim.brainid.mgt.user.persistence.UserAdminMapper.UserOrganizationRow;

final class UserOrganizationNames {

    private UserOrganizationNames() {
    }

    static Map<Long, List<String>> byAccount(
            UserAdminMapper users, OrganizationMapper organizations, List<UserAccountRow> rows) {
        if (rows.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> paths = paths(organizations);
        List<Long> accountIds = rows.stream().map(UserAccountRow::id).toList();
        Map<Long, List<String>> result = new HashMap<>();
        for (UserOrganizationRow row : users.findUserOrganizations(accountIds)) {
            String path = paths.get(row.organizationId());
            if (path != null) {
                result.computeIfAbsent(row.accountId(), key -> new ArrayList<>()).add(path);
            }
        }
        result.values().forEach(pathsOfAccount -> pathsOfAccount.sort(String::compareTo));
        return result;
    }

    private static Map<Long, String> paths(OrganizationMapper organizations) {
        List<OrganizationEntity> all = organizations.selectList(null);
        Map<Long, OrganizationEntity> byId = new HashMap<>();
        for (OrganizationEntity entity : all) {
            byId.put(entity.getId(), entity);
        }
        Map<Long, String> paths = new HashMap<>();
        for (OrganizationEntity entity : all) {
            Deque<String> names = new ArrayDeque<>();
            Set<Long> seen = new HashSet<>();
            for (OrganizationEntity cursor = entity; cursor != null && seen.add(cursor.getId()); ) {
                names.addFirst(cursor.getName());
                cursor = cursor.getParentId() == null ? null : byId.get(cursor.getParentId());
            }
            paths.put(entity.getId(), String.join(" > ", names));
        }
        return paths;
    }
}