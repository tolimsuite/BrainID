package cn.tolim.brainid.core.security.repository;

import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.core.security.role.Permission;
import cn.tolim.brainid.core.security.role.Role;

public interface RolePermissionRepository {

    List<Permission> findPermissionsByAccountId(long accountId);

    List<Role> findRolesByAccountId(long accountId);

    List<Role> listRoles();

    Optional<Role> findRoleByCode(String code);

    Role createRole(String code, String name);

    Permission createPermission(String code, String name, String resource, String action);

    void assignRoleToAccount(long accountId, long roleId);

    void grantPermissionToRole(long roleId, long permissionId);
}