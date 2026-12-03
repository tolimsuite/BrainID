package cn.tolim.brainid.communal.data.idm.service;

import cn.tolim.brainid.communal.data.idm.entity.GroupMember;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

import java.util.List;

public interface GroupMemberService extends IJpaService<GroupMember, String> {

    public int addDynamicMember(Groups dynamicGroup);

    public int deleteDynamicMember(Groups dynamicGroup);

    public int deleteByGroupId(String groupId);

    public int deleteByGroupId(String groupId, String instId);

    @Deprecated
    public List<UserInfo> queryMemberByGroupId(String groupId);

    public List<UserInfo> queryMemberByGroupId(String groupId, String instId);

    public JpaPageResults<Groups> noMember(GroupMember entity);

}
