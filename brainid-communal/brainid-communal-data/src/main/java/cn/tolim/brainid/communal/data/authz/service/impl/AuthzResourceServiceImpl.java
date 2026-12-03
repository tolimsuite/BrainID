package cn.tolim.brainid.communal.data.authz.service.impl;

import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.authz.entity.QueryAppResourceDto;
import cn.tolim.brainid.communal.data.authz.entity.QueryGroupMembersDto;
import cn.tolim.brainid.communal.data.authz.entity.QueryRoleMembersDto;
import cn.tolim.brainid.communal.data.authz.mapper.AuthzResourceMapper;
import cn.tolim.brainid.communal.data.authz.service.AuthzResourceService;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.permissions.entity.Resources;
import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Repository
public class AuthzResourceServiceImpl extends JpaServiceImpl<AuthzResourceMapper, UserInfo, String> implements AuthzResourceService {
    private static final Logger logger = LoggerFactory.getLogger(AuthzResourceServiceImpl.class);

    @Override
    public Set<Resources> getResourcesBySubject(UserInfo user, Apps app) {
        logger.debug("user {} , app {}", user, app);
        Set<Resources> resourcesList = new HashSet<>();

        QueryAppResourceDto dto = new QueryAppResourceDto(user.getId(), app.getId());
        dto.setInstId(user.getInstId());

        QueryGroupMembersDto queryGroupMembersDto = new QueryGroupMembersDto();
        queryGroupMembersDto.setInstId(user.getInstId());
        queryGroupMembersDto.add(user.getId());
        List<Groups> listGroup = getMapper().queryGroupsByMembers(queryGroupMembersDto);
        for (Groups group : listGroup) {
            dto.getGroupIds().add(group.getId());
        }

        List<Resources> groupResourcesList = queryResourcesByGroupId(dto);
        resourcesList.addAll(groupResourcesList);

        QueryRoleMembersDto queryRoleMembersDto = new QueryRoleMembersDto();
        queryRoleMembersDto.setAppId(app.getId());
        queryRoleMembersDto.setInstId(user.getInstId());
        queryRoleMembersDto.add(user.getId());
        List<Roles> listRoles = getMapper().queryRolesByMembers(queryRoleMembersDto);
        for (Roles role : listRoles) {
            dto.getRoleIds().add(role.getId());
        }
        List<Resources> roleResourcesList = queryResourcesByRoleId(dto);
        resourcesList.addAll(roleResourcesList);

        return resourcesList;
    }

    @Override
    public List<Resources> queryResourcesByGroupId(QueryAppResourceDto dto) {
        return getMapper().queryResourcesByGroupId(dto);
    }

    @Override
    public List<Resources> queryResourcesByRoleId(QueryAppResourceDto dto) {
        return getMapper().queryResourcesByRoleId(dto);
    }
}
