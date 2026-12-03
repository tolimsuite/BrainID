package cn.tolim.brainid.communal.data.idm.service;

import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

import java.util.List;

public interface GroupsService extends IJpaService<Groups, String> {

    public List<Groups> queryDynamicGroups(Groups groups);

    @Override
    public boolean deleteById(String groupId);

    public boolean deleteById(String groupId, String instId);

    @Deprecated
    public List<Groups> queryByUserId(String userId);

    public List<Groups> queryByUserId(String userId, String instId);

    public void refreshDynamicGroups(Groups dynamicGroup);

    public void refreshAllDynamicGroups();

}
