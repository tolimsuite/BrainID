package cn.tolim.brainid.openapi.identity;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.GroupMember;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupMemberService;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class OpenApiGroupService {

    private static final String GROUP_COLUMNS =
            "id, groupcode, groupname, category, status, createddate";
    private static final String MEMBER_COLUMNS = """
            select gm.id, gm.memberid, gm.type, gm.createddate,
                   u.username, u.displayname
              from brainid_group_member gm
              left join brainid_userinfo u
                     on u.id = gm.memberid and u.instid = gm.instid
             where gm.groupid = ? and gm.instid = ?
            """;
    private static final String MEMBER_FILTER =
            "groupid = ? and memberid = ? and type = ? and instid = ?";
    private static final int[] MEMBER_FILTER_TYPES = {java.sql.Types.VARCHAR,
            java.sql.Types.VARCHAR, java.sql.Types.VARCHAR, java.sql.Types.VARCHAR};
    private static final String DEFAULT_MEMBER_TYPE = "USER";

    private final GroupsService groupsService;
    private final GroupMemberService groupMemberService;
    private final UserInfoService userInfoService;
    private final JdbcTemplate jdbcTemplate;

    public OpenApiGroupService(GroupsService groupsService,
                               GroupMemberService groupMemberService,
                               UserInfoService userInfoService,
                               JdbcTemplate jdbcTemplate) {
        this.groupsService = groupsService;
        this.groupMemberService = groupMemberService;
        this.userInfoService = userInfoService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public OpenApiPage<GroupView> list(String instId, String name, int page, int size) {
        int pageNumber = OpenApiPage.pageNumber(page);
        int pageSize = OpenApiPage.pageSize(size);
        StringBuilder sql = new StringBuilder(
                "select " + GROUP_COLUMNS + " from brainid_groups where instid = ?");
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        if (StringUtils.isNotBlank(name)) {
            sql.append(" and groupname like concat('%', ?, '%')");
            arguments.add(name.trim());
        }
        Long total = jdbcTemplate.queryForObject("select count(*) from (" + sql + ") matched",
                Long.class, arguments.toArray());
        sql.append(" order by createddate desc, id desc limit ? offset ?");
        List<Object> pageArguments = new ArrayList<>(arguments);
        pageArguments.add(pageSize);
        pageArguments.add(OpenApiPage.offset(pageNumber, pageSize));
        List<GroupView> items = jdbcTemplate.query(sql.toString(),
                OpenApiGroupService::mapGroup, pageArguments.toArray());
        return OpenApiPage.of(items, pageNumber, pageSize, total == null ? 0L : total);
    }

    @Transactional(readOnly = true)
    public GroupView get(String instId, String id) {
        return view(requireGroup(instId, id));
    }

    // Group writes stay direct because the group projection does not carry createddate or modifieddate.
    @Transactional
    public GroupView create(String instId, GroupCreateRequest request) {
        Groups group = new Groups();
        group.setId(WebContext.genId());
        group.setInstId(instId);
        group.setGroupName(request.name().trim());
        group.setGroupCode(StringUtils.isBlank(request.code())
                ? group.getId() : request.code().trim());
        group.setCategory(Groups.Category.STATIC);
        group.setStatus(ConstsStatus.ACTIVE);
        group.setCreatedDate(new Date());
        if (!groupsService.insert(group)) {
            throw new ValidationException("GROUP_CREATE_FAILED", "Group could not be created");
        }
        return get(instId, group.getId());
    }

    @Transactional
    public GroupView update(String instId, String id, GroupUpdateRequest request) {
        Groups group = requireGroup(instId, id);
        if (request.name() != null) {
            group.setGroupName(request.name().trim());
        }
        if (request.code() != null) {
            group.setGroupCode(request.code().trim());
        }
        group.setModifiedDate(new Date());
        if (!groupsService.update(group)) {
            throw new ValidationException("GROUP_UPDATE_FAILED", "Group could not be updated");
        }
        return get(instId, id);
    }

    @Transactional
    public void delete(String instId, String id) {
        requireGroup(instId, id);
        if (!groupsService.deleteById(id, instId)) {
            throw new ValidationException("GROUP_DELETE_FAILED", "Group could not be deleted");
        }
    }

    @Transactional(readOnly = true)
    public OpenApiPage<GroupMemberView> members(String instId, String groupId,
                                                int page, int size) {
        requireGroup(instId, groupId);
        int pageNumber = OpenApiPage.pageNumber(page);
        int pageSize = OpenApiPage.pageSize(size);
        Long total = jdbcTemplate.queryForObject(
                "select count(*) from brainid_group_member where groupid = ? and instid = ?",
                Long.class, groupId, instId);
        List<GroupMemberView> items = jdbcTemplate.query(
                MEMBER_COLUMNS + " order by gm.createddate, gm.id limit ? offset ?",
                OpenApiGroupService::mapMember,
                groupId, instId, pageSize, OpenApiPage.offset(pageNumber, pageSize));
        return OpenApiPage.of(items, pageNumber, pageSize, total == null ? 0L : total);
    }

    @Transactional
    public OpenApiPage<GroupMemberView> addMembers(String instId, String groupId,
                                                   GroupMemberAddRequest request) {
        Groups group = requireGroup(instId, groupId);
        String type = StringUtils.isBlank(request.type())
                ? DEFAULT_MEMBER_TYPE : request.type().trim();
        Set<String> memberIds = new LinkedHashSet<>(request.memberIds());
        for (String memberId : memberIds) {
            addMember(instId, group, memberId.trim(), type);
        }
        return members(instId, groupId, 1, OpenApiPage.MAX_SIZE);
    }

    @Transactional
    public void removeMembers(String instId, String groupId, List<String> memberIds) {
        requireGroup(instId, groupId);
        for (String memberId : memberIds) {
            GroupMember member = groupMemberService.findOne(
                    "groupid = ? and memberid = ? and instid = ?",
                    new Object[]{groupId, memberId.trim(), instId},
                    new int[]{java.sql.Types.VARCHAR, java.sql.Types.VARCHAR,
                            java.sql.Types.VARCHAR});
            if (member == null) {
                throw new NotFoundException("GROUP_MEMBER_NOT_FOUND",
                        "Group member was not found: " + memberId);
            }
            if (!groupMemberService.delete(member.getId(), instId)) {
                throw new ValidationException("GROUP_MEMBER_DELETE_FAILED",
                        "Group member could not be removed: " + memberId);
            }
        }
    }

    private void addMember(String instId, Groups group, String memberId, String type) {
        UserInfo member = userInfoService.get(memberId, instId);
        if (member == null) {
            throw new NotFoundException("GROUP_MEMBER_NOT_FOUND",
                    "Group member was not found: " + memberId);
        }
        GroupMember stored = groupMemberService.findOne(MEMBER_FILTER,
                new Object[]{group.getId(), member.getId(), type, instId}, MEMBER_FILTER_TYPES);
        if (stored != null) {
            return;
        }
        GroupMember groupMember = new GroupMember(group.getId(), group.getGroupName(),
                member.getId(), member.getDisplayName(), type, instId);
        groupMember.setId(WebContext.genId());
        try {
            if (groupMemberService.insert(groupMember)) {
                return;
            }
        } catch (DataIntegrityViolationException exception) {
            // The membership unique key already holds this member, so a retried add is a conflict.
            throw new ConflictException("GROUP_MEMBER_CONFLICT",
                    "Group member already exists: " + memberId, exception);
        }
        throw new ValidationException("GROUP_MEMBER_CREATE_FAILED",
                "Group member could not be added: " + memberId);
    }

    private Groups requireGroup(String instId, String id) {
        Groups group = groupsService.get(id, instId);
        if (group == null) {
            throw new NotFoundException("GROUP_NOT_FOUND", "Group was not found: " + id);
        }
        return group;
    }

    private static GroupView view(Groups group) {
        return new GroupView(
                group.getId(),
                group.getGroupName(),
                group.getGroupCode(),
                group.getCategory(),
                group.getStatus() == ConstsStatus.ACTIVE,
                group.getStatus(),
                group.getCreatedDate());
    }

    private static GroupView mapGroup(java.sql.ResultSet resultSet, int rowNumber)
            throws java.sql.SQLException {
        int status = resultSet.getInt("status");
        return new GroupView(
                resultSet.getString("id"),
                resultSet.getString("groupname"),
                resultSet.getString("groupcode"),
                resultSet.getString("category"),
                status == ConstsStatus.ACTIVE,
                status,
                resultSet.getTimestamp("createddate"));
    }

    private static GroupMemberView mapMember(java.sql.ResultSet resultSet, int rowNumber)
            throws java.sql.SQLException {
        return new GroupMemberView(
                resultSet.getString("id"),
                resultSet.getString("memberid"),
                resultSet.getString("username"),
                resultSet.getString("displayname"),
                resultSet.getString("type"),
                resultSet.getTimestamp("createddate"));
    }
}