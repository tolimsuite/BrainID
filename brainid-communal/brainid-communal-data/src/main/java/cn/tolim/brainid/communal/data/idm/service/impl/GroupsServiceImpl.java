package cn.tolim.brainid.communal.data.idm.service.impl;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.util.text.StrUtils;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.mapper.GroupsMapper;
import cn.tolim.brainid.communal.data.idm.service.GroupMemberService;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import cn.tolim.brainid.communal.data.organization.entity.Institutions;
import cn.tolim.brainid.communal.data.organization.service.InstitutionsService;
import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.util.List;

@Repository
public class GroupsServiceImpl extends JpaServiceImpl<GroupsMapper, Groups, String> implements GroupsService {
    static final Logger _logger = LoggerFactory.getLogger(GroupsServiceImpl.class);

    @Autowired
    GroupMemberService groupMemberService;

    @Autowired
    InstitutionsService institutionsService;

    @Override
    public List<Groups> queryDynamicGroups(Groups groups) {
        return this.getMapper().queryDynamic(groups);
    }

    @Override
    public boolean deleteById(String groupId) {
        return deleteById(groupId, null);
    }

    @Override
    public boolean deleteById(String groupId, String instId) {
        if (instId == null) {
            boolean deleted = super.delete(groupId);
            if (deleted) {
                groupMemberService.deleteByGroupId(groupId);
            }
            return deleted;
        }
        boolean deleted = super.delete(groupId, instId);
        if (deleted) {
            groupMemberService.deleteByGroupId(groupId, instId);
        }
        return deleted;
    }

    @Override
    @Deprecated
    public List<Groups> queryByUserId(String userId) {
        return this.getMapper().queryByUserId(userId);
    }

    @Override
    public List<Groups> queryByUserId(String userId, String instId) {
        return this.getMapper().queryByUserIdAndInstId(userId, instId);
    }

    @Override
    public void refreshDynamicGroups(Groups dynamicGroup) {
        if (dynamicGroup.getCategory() == null) {
            return;
        }
        if (dynamicGroup.getCategory().equals(Roles.Category.DYNAMIC)) {
            if (StringUtils.isNotBlank(dynamicGroup.getOrgIdsList())) {
                dynamicGroup.setOrgIds(StrUtils.string2List(dynamicGroup.getOrgIdsList(), ","));
                _logger.debug("OrgIds {}", dynamicGroup.getOrgIds());
            }
            groupMemberService.deleteDynamicMember(dynamicGroup);
            groupMemberService.addDynamicMember(dynamicGroup);
        }
    }

    @Override
    public void refreshAllDynamicGroups() {
        List<Institutions> instList =
                institutionsService.find("where status = ? ", new Object[]{ConstsStatus.ACTIVE}, new int[]{Types.INTEGER});
        for (Institutions inst : instList) {
            Groups group = new Groups();
            group.setInstId(inst.getId());
            List<Groups> groupsList = queryDynamicGroups(group);
            for (Groups g : groupsList) {
                _logger.debug("role {}", g);
                refreshDynamicGroups(g);
            }
        }
    }

}
