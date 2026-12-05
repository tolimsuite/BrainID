package cn.tolim.brainid.mgpt.group;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.ActorResolver;
import cn.tolim.brainid.communal.data.eventsourcing.group.GroupCommandService;
import cn.tolim.brainid.communal.data.eventsourcing.group.GroupMemberRef;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class GroupMemberApplicationService {

    private final GroupMemberService groupMemberService;
    private final GroupsService groupsService;
    private final UserInfoService userInfoService;
    private final AdminDtoMapper dtoMapper;
    private final GroupCommandService groupCommandService;
    private final ActorResolver actorResolver;

    public GroupMemberApplicationService(GroupMemberService groupMemberService,
                                         GroupsService groupsService,
                                         UserInfoService userInfoService,
                                         AdminDtoMapper dtoMapper,
                                         GroupCommandService groupCommandService,
                                         ActorResolver actorResolver) {
        this.groupMemberService = groupMemberService;
        this.groupsService = groupsService;
        this.userInfoService = userInfoService;
        this.dtoMapper = dtoMapper;
        this.groupCommandService = groupCommandService;
        this.actorResolver = actorResolver;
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
        String type = StringUtils.isBlank(request.type()) ? "USER" : request.type();
        requireGroup(request.groupId(), currentUser);
        List<GroupMemberRef> members = new ArrayList<>();
        for (String memberId : request.memberId().split(",")) {
            if (StringUtils.isBlank(memberId)) {
                continue;
            }
            requireMember(memberId, type, currentUser);
            members.add(new GroupMemberRef(memberId, type));
        }
        if (members.isEmpty()) {
            throw new ValidationException("GROUP_MEMBER_REQUIRED",
                    "At least one member id is required");
        }
        groupCommandService.addMembers(currentUser.getInstId(), request.groupId(), members,
                actorResolver.resolve());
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
        List<String> groupIds = new ArrayList<>();
        for (String groupId : request.groupId().split(",")) {
            if (StringUtils.isBlank(groupId)) {
                continue;
            }
            requireGroup(groupId, currentUser);
            groupIds.add(groupId);
        }
        if (groupIds.isEmpty()) {
            throw new ValidationException("GROUP_REQUIRED",
                    "At least one group id is required");
        }
        Actor actor = actorResolver.resolve();
        List<GroupMemberRef> member = List.of(new GroupMemberRef(user.getId(), "USER"));
        for (String groupId : groupIds) {
            groupCommandService.addMembers(currentUser.getInstId(), groupId, member, actor);
        }
    }

    @Transactional
    public void delete(List<String> ids, UserInfo currentUser) {
        Map<String, List<GroupMemberRef>> removals = new LinkedHashMap<>();
        for (String id : ids) {
            GroupMember member = groupMemberService.get(id, currentUser.getInstId());
            if (member == null) {
                throw new NotFoundException("GROUP_MEMBER_NOT_FOUND",
                        "Group member was not found: " + id);
            }
            removals.computeIfAbsent(member.getGroupId(), key -> new ArrayList<>())
                    .add(new GroupMemberRef(member.getMemberId(), member.getType()));
        }
        Actor actor = actorResolver.resolve();
        removals.forEach((groupId, members) -> groupCommandService.removeMembers(
                currentUser.getInstId(), groupId, members, actor));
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