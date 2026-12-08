package cn.tolim.brainid.core.security.permission;

import java.util.List;
import java.util.OptionalLong;
import java.util.regex.Pattern;

import cn.tolim.brainid.core.security.repository.RolePermissionRepository;
import cn.tolim.brainid.core.security.role.Permission;
import cn.tolim.brainid.core.security.role.Role;

public final class RepositoryRolePermissionSource implements RolePermissionSource {

    private static final Pattern ACCOUNT_ID = Pattern.compile("[0-9]+");

    private final RolePermissionRepository repository;

    public RepositoryRolePermissionSource(RolePermissionRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<String> permissions(String loginId) {
        OptionalLong accountId = accountId(loginId);
        if (accountId.isEmpty()) {
            return List.of();
        }
        return repository.findPermissionsByAccountId(accountId.getAsLong()).stream()
                .map(Permission::code)
                .toList();
    }

    @Override
    public List<String> roles(String loginId) {
        OptionalLong accountId = accountId(loginId);
        if (accountId.isEmpty()) {
            return List.of();
        }
        return repository.findRolesByAccountId(accountId.getAsLong()).stream()
                .map(Role::code)
                .toList();
    }

    private static OptionalLong accountId(String loginId) {
        if (loginId == null || !ACCOUNT_ID.matcher(loginId).matches()) {
            return OptionalLong.empty();
        }
        try {
            return OptionalLong.of(Long.parseLong(loginId));
        } catch (NumberFormatException e) {
            return OptionalLong.empty();
        }
    }
}