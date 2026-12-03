package cn.tolim.brainid.communal.data.idm.mapper;

import cn.tolim.brainid.communal.data.idm.entity.GroupMember;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;


public interface GroupMemberMapper extends IJpaMapper<GroupMember, String> {

    public List<GroupMember> memberIn(GroupMember entity);

    public List<GroupMember> memberNotIn(GroupMember entity);

    public List<Groups> noMember(GroupMember entity);

    public int addDynamicMember(Groups dynamicRole);

    public int deleteDynamicMember(Groups dynamicRole);

    public int deleteByGroupId(String groupId);

    public int deleteByGroupIdAndInstId(@Param("groupId") String groupId,
                                        @Param("instId") String instId);

    @Deprecated
    public List<UserInfo> queryMemberByGroupId(String groupId);

    public List<UserInfo> queryMemberByGroupIdAndInstId(@Param("groupId") String groupId,
                                                        @Param("instId") String instId);


}
