package cn.tolim.brainid.communal.data.permissions.service.impl;

import cn.tolim.brainid.communal.data.permissions.entity.Permission;
import cn.tolim.brainid.communal.data.permissions.mapper.PermissionMapper;
import cn.tolim.brainid.communal.data.permissions.service.PermissionService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class PermissionServiceImpl extends JpaServiceImpl<PermissionMapper, Permission, String> implements PermissionService {
    static final Logger _logger = LoggerFactory.getLogger(PermissionServiceImpl.class);

    @Override
    public boolean insertGroupPrivileges(List<Permission> rolePermissionsList) {
        return getMapper().insertGroupPrivileges(rolePermissionsList) > 0;
    }

    @Override
    public boolean deleteGroupPrivileges(List<Permission> rolePermissionsList) {
        return getMapper().deleteGroupPrivileges(rolePermissionsList) > 0;
    }

    @Override
    public List<Permission> queryGroupPrivileges(Permission rolePermissions) {
        return getMapper().queryGroupPrivileges(rolePermissions);
    }

}
