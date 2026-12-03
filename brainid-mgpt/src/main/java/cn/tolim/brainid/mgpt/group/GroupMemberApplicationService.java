package cn.tolim.brainid.mgpt.group;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.idm.entity.GroupMember;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupMemberService;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class GroupMemberApplicationService {

    private final GroupMemberService groupMemberService;
    private final GroupsService groupsService;
    private final UserInfoService userInfoService;
    private final AuthorizationVersionService versionService;
    private final AdminDtoMapper dtoMapper;

    public GroupMemberApplicationService(GroupMemberService groupMemberService,
                                         GroupsService groupsService,
                                         UserInfoService userInfoService,
                                         AuthorizationVersionService versionService,
                                         AdminDtoMapper dtoMapper) {
        this.groupMemberService = groupMemberService;
        this.groupsService = groupsService;
        this.userInfoService = userInfoService;
        this.versionService = versionService;
        this.dtoMapper = dtoMapper;
    }

    @Transactional(readOnly = true)
    public PageResult<GroupMemberView> fetch(GroupMemberQuery query, UserInfo currentUser) {
        GroupMember entity = toEntity(query, currentUser);
        return PageResult.from(groupMemberService.fetchPageResults(entity), this::view);
    }

    @Transactional(readOnly = true)
    public PageResult<GroupMemberView> membersIn(GroupMemberQuery query, UserInfo currentUser) {
        GroupMember entity = toEntity(query, currentUser);
        return PageResult.from(groupMemberService.fetchPageResults("memberIn", entity),
                this::view);
    }

    @Transactional(readOnly = true)
    public PageResult<GroupMemberView> membersNotIn(GroupMemberQuery query,
                                                    UserInfo currentUser) {
        GroupMember entity = toEntity(query, currentUser);
        return PageResult.from(groupMemberService.fetchPageResults("memberNotIn", entity),
                this::view);
    }

    @Transactional(readOnly = true)
    public PageResult<GroupView> groupsWithoutMember(GroupMemberQuery query,
                                                     UserInfo currentUser) {
        GroupMember entity = toEntity(query, currentUser);
        JpaPageResults<Groups> results = groupMemberService.noMember(entity);
        return PageResult.from(results, group -> dtoMapper.view(group, GroupView.class));
    }

    @Transactional
    public void addMembers(GroupMemberView request, UserInfo currentUser) {
        if (request == null || StringUtils.isBlank(request.groupId())) {
            throw new ValidationException("GROUP_REQUIRED",
                    "A group id is required when adding members");
        }
        if (StringUtils.isBlank(request.memberId())) {
            throw new ValidationException("GROUP_MEMBER_REQUIRED",
                    "At least one member id is required");
        }
        String[] memberIds = request.memberId().split(",");
        String[] memberNames = request.memberName() == null
                ? new String[memberIds.length] : request.memberName().split(",");
        String type = StringUtils.isBlank(request.type()) ? "USER" : request.type();
        requireGroup(request.groupId(), currentUser);
        for (int index = 0; index < memberIds.length; index++) {
            if (StringUtils.isBlank(memberIds[index])) {
                continue;
            }
            requireMember(memberIds[index], type, currentUser);
            String memberName = index < memberNames.length ? memberNames[index] : null;
            GroupMember member = new GroupMember(
                    request.groupId(),
                    request.groupName(),
                    memberIds[index],
                    memberName,
                    type,
                    currentUser.getInstId());
            member.setId(WebContext.genId());
            if (!groupMemberService.insert(member)) {
                throw new ValidationException("GROUP_MEMBER_CREATE_FAILED",
                        "Group member could not be added");
            }
        }
        versionService.bumpTenant(currentUser.getInstId());
    }

    @Transactional
    public void addMemberToGroups(GroupMemberView request, UserInfo currentUser) {
        if (request == null || StringUtils.isBlank(request.username())) {
            throw new ValidationException("USERNAME_REQUIRED",
                    "A username is required when adding a member to groups");
        }
        UserInfo user = userInfoService.findByUsernameAndInstId(request.username(),
                currentUser.getInstId());
        if (user == null) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + request.username());
        }
        if (StringUtils.isBlank(request.groupId())) {
            throw new ValidationException("GROUP_REQUIRED",
                    "At least one group id is required");
        }
        String[] groupIds = request.groupId().split(",");
        String[] groupNames = request.groupName() == null
                ? new String[groupIds.length] : request.groupName().split(",");
        for (int index = 0; index < groupIds.length; index++) {
            if (StringUtils.isBlank(groupIds[index])) {
                continue;
            }
            requireGroup(groupIds[index], currentUser);
            String groupName = index < groupNames.length ? groupNames[index] : null;
            GroupMember member = new GroupMember(
                    groupIds[index],
                    groupName,
                    user.getId(),
                    user.getDisplayName(),
                    "USER",
                    currentUser.getInstId());
            member.setId(WebContext.genId());
            if (!groupMemberService.insert(member)) {
                throw new ValidationException("GROUP_MEMBER_CREATE_FAILED",
                        "Group member could not be added");
            }
        }
        versionService.bumpTenant(currentUser.getInstId());
    }

    @Transactional
    public void delete(List<String> ids, UserInfo currentUser) {
        for (String id : ids) {
            GroupMember member = groupMemberService.get(id, currentUser.getInstId());
            if (member == null) {
                throw new NotFoundException("GROUP_MEMBER_NOT_FOUND",
                        "Group member was not found: " + id);
            }
            if (!groupMemberService.delete(id)) {
                throw new ValidationException("GROUP_MEMBER_DELETE_FAILED",
                        "Group members could not be deleted");
            }
        }
        versionService.bumpTenant(currentUser.getInstId());
    }

    private void requireGroup(String groupId, UserInfo currentUser) {
        Groups group = groupsService.get(groupId, currentUser.getInstId());
        if (group == null) {
            throw new NotFoundException("GROUP_NOT_FOUND",
                    "Group was not found: " + groupId);
        }
    }

    private void requireMember(String memberId, String type, UserInfo currentUser) {
        if ("USER".equalsIgnoreCase(type) && userInfoService.get(
                memberId, currentUser.getInstId()) == null) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + memberId);
        }
    }

    private GroupMember toEntity(GroupMemberQuery query, UserInfo currentUser) {
        GroupMember entity = dtoMapper.entity(query, GroupMember.class);
        entity.setInstId(currentUser.getInstId());
        if (query.pageNumber() != null) {
            entity.setPageNumber(query.pageNumber());
        }
        if (query.pageSize() != null) {
            entity.setPageSize(query.pageSize());
        } else if (query.rows() != null) {
            entity.setRows(query.rows());
        }
        if (query.startRow() != null) {
            entity.setStartRow(query.startRow());
        }
        entity.setSortKey(query.sortKey());
        entity.setSortOrder(query.sortOrder());
        return entity;
    }

    private GroupMemberView view(GroupMember member) {
        return dtoMapper.view(member, GroupMemberView.class);
    }
}
