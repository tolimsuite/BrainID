package cn.tolim.brainid.communal.data.permissions.mapper;

import cn.tolim.brainid.communal.data.permissions.entity.PermissionRole;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

import java.util.List;


public interface PermissionRoleMapper extends IJpaMapper<PermissionRole, String> {

    public int insertPermissionRoles(List<PermissionRole> permissionRolesList);

    public int deletePermissionRoles(List<PermissionRole> permissionRolesList);

    public List<PermissionRole> queryPermissionRoles(PermissionRole permissionRole);

}
