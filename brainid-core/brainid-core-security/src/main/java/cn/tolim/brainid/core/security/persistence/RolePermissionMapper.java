package cn.tolim.brainid.core.security.persistence;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;

public interface RolePermissionMapper {

    @Insert("insert into brainid_role_permissions (role_id, permission_id) values (#{roleId}, #{permissionId})")
    int insert(@Param("roleId") long roleId, @Param("permissionId") long permissionId);
}