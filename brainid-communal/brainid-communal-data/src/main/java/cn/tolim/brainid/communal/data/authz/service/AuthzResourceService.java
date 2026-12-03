package cn.tolim.brainid.communal.data.authz.service;

import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.authz.entity.QueryAppResourceDto;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.permissions.entity.Resources;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

import java.util.List;
import java.util.Set;

public interface AuthzResourceService extends IJpaService<UserInfo, String> {

    public Set<Resources> getResourcesBySubject(UserInfo user, Apps app);

    public List<Resources> queryResourcesByGroupId(QueryAppResourceDto dto);

    public List<Resources> queryResourcesByRoleId(QueryAppResourceDto dto);
}
