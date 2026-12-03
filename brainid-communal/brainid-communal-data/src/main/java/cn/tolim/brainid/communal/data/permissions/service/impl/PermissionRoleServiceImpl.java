package cn.tolim.brainid.communal.data.permissions.service.impl;

import cn.tolim.brainid.communal.data.permissions.entity.PermissionRole;
import cn.tolim.brainid.communal.data.permissions.mapper.PermissionRoleMapper;
import cn.tolim.brainid.communal.data.permissions.service.PermissionRoleService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class PermissionRoleServiceImpl extends JpaServiceImpl<PermissionRoleMapper, PermissionRole, String> implements PermissionRoleService {
    static final Logger _logger = LoggerFactory.getLogger(PermissionRoleServiceImpl.class);


    @Override
    public boolean insertPermissionRoles(List<PermissionRole> permissionRolesList) {
        return getMapper().insertPermissionRoles(permissionRolesList) > 0;
    }

    @Override
    public boolean deletePermissionRoles(List<PermissionRole> permissionRolesList) {
        return getMapper().deletePermissionRoles(permissionRolesList) > 0;
    }

    @Override
    public List<PermissionRole> queryPermissionRoles(PermissionRole permissionRole) {
        return getMapper().queryPermissionRoles(permissionRole);
    }

}
