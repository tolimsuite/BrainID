package cn.tolim.brainid.core.security.persistence;

import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.sql.SqlStateErrors;
import cn.tolim.brainid.core.security.error.SecurityErrorCodes;
import cn.tolim.brainid.core.security.repository.RolePermissionRepository;
import cn.tolim.brainid.core.security.role.Permission;
import cn.tolim.brainid.core.security.role.Role;
import cn.tolim.brainid.core.security.role.RoleStatus;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.exceptions.PersistenceException;
import org.springframework.dao.DuplicateKeyException;

public final class MybatisRolePermissionRepository implements RolePermissionRepository {

    private final RoleMapper roles;
    private final PermissionMapper permissions;
    private final AccountRoleMapper accountRoles;
    private final RolePermissionMapper rolePermissions;
    private final AccountMapper accounts;

    public MybatisRolePermissionRepository(
            RoleMapper roles,
            PermissionMapper permissions,
            AccountRoleMapper accountRoles,
            RolePermissionMapper rolePermissions,
            AccountMapper accounts) {
        this.roles = roles;
        this.permissions = permissions;
        this.accountRoles = accountRoles;
        this.rolePermissions = rolePermissions;
        this.accounts = accounts;
    }

    @Override
    public List<Permission> findPermissionsByAccountId(long accountId) {
        return permissions.selectByAccountId(accountId, RoleStatus.ACTIVE.databaseValue()).stream()
                .map(MybatisRolePermissionRepository::toPermission)
                .toList();
    }

    @Override
    public List<Role> findRolesByAccountId(long accountId) {
        return roles.selectByAccountId(accountId, RoleStatus.ACTIVE.databaseValue()).stream()
                .map(MybatisRolePermissionRepository::toRole)
                .toList();
    }

    @Override
    public List<Role> listRoles() {
        return roles.selectList(Wrappers.<RoleEntity>lambdaQuery().orderByAsc(RoleEntity::getCode)).stream()
                .map(MybatisRolePermissionRepository::toRole)
                .toList();
    }

    @Override
    public Optional<Role> findRoleByCode(String code) {
        RoleEntity entity = roles.selectOne(Wrappers.<RoleEntity>lambdaQuery().eq(RoleEntity::getCode, code));
        return Optional.ofNullable(entity).map(MybatisRolePermissionRepository::toRole);
    }

    @Override
    public Role createRole(String code, String name) {
        RoleEntity entity = new RoleEntity();
        entity.setCode(code);
        entity.setName(name);
        entity.setStatus(RoleStatus.ACTIVE.databaseValue());
        try {
            roles.insert(entity);
        } catch (DuplicateKeyException e) {
            throw roleCodeTaken(code);
        } catch (PersistenceException e) {
            if (SqlStateErrors.isUniqueViolation(e)) {
                throw roleCodeTaken(code);
            }
            throw e;
        }
        return toRole(entity);
    }

    @Override
    public Permission createPermission(String code, String name, String resource, String action) {
        PermissionEntity entity = new PermissionEntity();
        entity.setCode(code);
        entity.setName(name);
        entity.setResource(resource);
        entity.setAction(action);
        try {
            permissions.insert(entity);
        } catch (DuplicateKeyException e) {
            throw permissionCodeTaken(code);
        } catch (PersistenceException e) {
            if (SqlStateErrors.isUniqueViolation(e)) {
                throw permissionCodeTaken(code);
            }
            throw e;
        }
        return toPermission(entity);
    }

    @Override
    public void assignRoleToAccount(long accountId, long roleId) {
        requireRole(roleId);
        if (!accounts.existsById(accountId)) {
            throw new NotFoundException(SecurityErrorCodes.ACCOUNT_NOT_FOUND, "account not found: " + accountId);
        }
        try {
            accountRoles.insert(accountId, roleId);
        } catch (DuplicateKeyException e) {
            throw roleAlreadyAssigned(accountId, roleId);
        } catch (PersistenceException e) {
            if (SqlStateErrors.isUniqueViolation(e)) {
                throw roleAlreadyAssigned(accountId, roleId);
            }
            throw e;
        }
    }

    @Override
    public void grantPermissionToRole(long roleId, long permissionId) {
        requireRole(roleId);
        if (permissions.selectById(permissionId) == null) {
            throw new NotFoundException(
                    SecurityErrorCodes.PERMISSION_NOT_FOUND, "permission not found: " + permissionId);
        }
        try {
            rolePermissions.insert(roleId, permissionId);
        } catch (DuplicateKeyException e) {
            throw permissionAlreadyGranted(roleId, permissionId);
        } catch (PersistenceException e) {
            if (SqlStateErrors.isUniqueViolation(e)) {
                throw permissionAlreadyGranted(roleId, permissionId);
            }
            throw e;
        }
    }

    private void requireRole(long roleId) {
        if (roles.selectById(roleId) == null) {
            throw new NotFoundException(SecurityErrorCodes.ROLE_NOT_FOUND, "role not found: " + roleId);
        }
    }

    private static ConflictException roleCodeTaken(String code) {
        return new ConflictException(SecurityErrorCodes.ROLE_CODE_TAKEN, "role code is already taken: " + code);
    }

    private static ConflictException permissionCodeTaken(String code) {
        return new ConflictException(
                SecurityErrorCodes.PERMISSION_CODE_TAKEN, "permission code is already taken: " + code);
    }

    private static ConflictException roleAlreadyAssigned(long accountId, long roleId) {
        return new ConflictException(
                SecurityErrorCodes.ROLE_ALREADY_ASSIGNED,
                "role " + roleId + " is already assigned to account " + accountId);
    }

    private static ConflictException permissionAlreadyGranted(long roleId, long permissionId) {
        return new ConflictException(
                SecurityErrorCodes.PERMISSION_ALREADY_GRANTED,
                "permission " + permissionId + " is already granted to role " + roleId);
    }

    private static Role toRole(RoleEntity entity) {
        return new Role(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                RoleStatus.fromDatabase(entity.getStatus()),
                entity.getVersion(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    private static Permission toPermission(PermissionEntity entity) {
        return new Permission(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getResource(),
                entity.getAction(),
                entity.getVersion(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}