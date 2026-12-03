package cn.tolim.brainid.communal.data.idm.service.impl;

import cn.tolim.brainid.communal.data.idm.entity.GroupMember;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.mapper.GroupMemberMapper;
import cn.tolim.brainid.communal.data.idm.service.GroupMemberService;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class GroupMemberServiceImpl extends JpaServiceImpl<GroupMemberMapper, GroupMember, String> implements GroupMemberService {
    static final Logger _logger = LoggerFactory.getLogger(GroupMemberServiceImpl.class);

    @Override
    public int addDynamicMember(Groups dynamicGroup) {
        return getMapper().addDynamicMember(dynamicGroup);
    }

    @Override
    public int deleteDynamicMember(Groups dynamicGroup) {
        return getMapper().deleteDynamicMember(dynamicGroup);
    }

    @Override
    public int deleteByGroupId(String groupId) {
        return getMapper().deleteByGroupId(groupId);
    }

    @Override
    public int deleteByGroupId(String groupId, String instId) {
        return getMapper().deleteByGroupIdAndInstId(groupId, instId);
    }

    @Override
    @Deprecated
    public List<UserInfo> queryMemberByGroupId(String groupId) {
        return getMapper().queryMemberByGroupId(groupId);
    }

    @Override
    public List<UserInfo> queryMemberByGroupId(String groupId, String instId) {
        return getMapper().queryMemberByGroupIdAndInstId(groupId, instId);
    }


    @Override
    public JpaPageResults<Groups> noMember(GroupMember entity) {
        entity.build();
        List<Groups> resultslist = null;
        try {
            resultslist = getMapper().noMember(entity);
        } catch (Exception e) {
            _logger.error("queryPageResults Exception ", e);
        }
        Integer records = JpaPageResults.parseRecords(resultslist);
        Integer totalCount = fetchCount(entity, resultslist);
        return new JpaPageResults<Groups>(entity.getPageNumber(), entity.getPageSize(), records, totalCount, resultslist);
    }

}
