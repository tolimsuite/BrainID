package cn.tolim.brainid.communal.identity.scim;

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
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.identity.scim.patch.ScimPatch;
import cn.tolim.brainid.communal.identity.scim.patch.ScimPatchApplier;
import cn.tolim.brainid.communal.identity.scim.resources.ScimGroup;
import cn.tolim.brainid.communal.identity.scim.resources.ScimMemberRef;
import cn.tolim.brainid.communal.identity.scim.resources.ScimMeta;
import cn.tolim.brainid.communal.identity.scim.resources.ScimParameters;
import cn.tolim.brainid.communal.identity.scim.resources.ScimSearchResult;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Types;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ScimGroupService {

    private static final String DEFAULT_MEMBER_TYPE = "USER";
    private static final String MEMBER_FILTER = "groupid = ? and memberid = ? and instid = ?";
    private static final int[] MEMBER_FILTER_TYPES =
            {Types.VARCHAR, Types.VARCHAR, Types.VARCHAR};

    private final GroupsService groupsService;
    private final GroupMemberService groupMemberService;
    private final UserInfoService userInfoService;

    public ScimGroupService(GroupsService groupsService,
                            GroupMemberService groupMemberService,
                            UserInfoService userInfoService) {
        this.groupsService = groupsService;
        this.groupMemberService = groupMemberService;
        this.userInfoService = userInfoService;
    }

    @Transactional(readOnly = true)
    public ScimGroup get(String instId, String id) {
        return toScimGroup(requireGroup(instId, id), storedMembers(instId, id));
    }

    @Transactional(readOnly = true)
    public ScimSearchResult<ScimGroup> search(String instId, ScimParameters parameters) {
        parameters.parse();
        Groups queryModel = new Groups();
        queryModel.setInstId(instId);
        queryModel.setPageSize(parameters.getCount());
        queryModel.calculate(parameters.getStartIndex());
        JpaPageResults<Groups> results = groupsService.fetchPageResults(queryModel);
        List<ScimGroup> rows = new ArrayList<>();
        for (Groups group : results.getRows()) {
            rows.add(toScimGroup(group, null));
        }
        return new ScimSearchResult<>(rows, results.getRecords(),
                queryModel.getPageSize(), parameters.getStartIndex());
    }

    @Transactional
    public ScimGroup create(String instId, ScimGroup scimGroup) {
        Groups group = toGroup(scimGroup);
        requireDisplayName(group);
        group.setInstId(instId);
        if (!groupsService.insert(group)) {
            throw new ValidationException("SCIM_GROUP_CREATE_FAILED",
                    "Group could not be created");
        }
        return get(instId, group.getId());
    }

    @Transactional
    public ScimGroup replace(String instId, String id, ScimGroup scimGroup) {
        requireGroup(instId, id);
        Groups group = toGroup(scimGroup);
        requireDisplayName(group);
        group.setId(id);
        group.setInstId(instId);
        if (!groupsService.update(group)) {
            throw new ValidationException("SCIM_GROUP_UPDATE_FAILED",
                    "Group could not be updated: " + id);
        }
        if (scimGroup.getMembers() != null) {
            syncMembers(instId, id, scimGroup.getMembers());
        }
        return get(instId, id);
    }

    @Transactional
    public ScimGroup patch(String instId, String id, ScimPatch patch) {
        Groups existing = requireGroup(instId, id);
        ScimGroup current = toScimGroup(existing, storedMembers(instId, id));
        ScimGroup patched = ScimPatchApplier.apply(current, patch);
        Groups group = toGroup(patched);
        requireDisplayName(group);
        group.setId(id);
        group.setInstId(instId);
        // The member sync below shares this transaction, so a failed member write rolls the group row back.
        if (!groupsService.update(group)) {
            throw new ValidationException("SCIM_GROUP_UPDATE_FAILED",
                    "Group could not be updated: " + id);
        }
        syncMembers(instId, id, patched.getMembers());
        return get(instId, id);
    }

    @Transactional
    public void delete(String instId, String id) {
        requireGroup(instId, id);
        if (!groupsService.deleteById(id, instId)) {
            throw new ValidationException("SCIM_GROUP_DELETE_FAILED",
                    "Group could not be deleted: " + id);
        }
        groupMemberService.deleteByGroupId(id, instId);
    }

    private Groups requireGroup(String instId, String id) {
        Groups group = groupsService.get(id, instId);
        if (group == null) {
            throw new NotFoundException("SCIM_GROUP_NOT_FOUND", "Group was not found: " + id);
        }
        return group;
    }

    private static void requireDisplayName(Groups group) {
        if (StringUtils.isBlank(group.getGroupName())) {
            throw new ValidationException("SCIM_GROUP_NAME_REQUIRED",
                    "A group displayName is required");
        }
    }

    private Set<ScimMemberRef> storedMembers(String instId, String groupId) {
        Set<ScimMemberRef> members = new LinkedHashSet<>();
        for (UserInfo user : groupMemberService.queryMemberByGroupId(groupId, instId)) {
            members.add(new ScimMemberRef(user.getDisplayName(), user.getId()));
        }
        return members;
    }

    private void syncMembers(String instId, String groupId, Set<ScimMemberRef> desired) {
        Map<String, ScimMemberRef> target = new LinkedHashMap<>();
        if (desired != null) {
            for (ScimMemberRef member : desired) {
                target.put(member.getValue(), member);
            }
        }
        Set<String> currentIds = new HashSet<>();
        for (UserInfo user : groupMemberService.queryMemberByGroupId(groupId, instId)) {
            currentIds.add(user.getId());
            if (!target.containsKey(user.getId())) {
                deleteMember(instId, groupId, user.getId());
            }
        }
        for (ScimMemberRef member : target.values()) {
            if (!currentIds.contains(member.getValue())) {
                addMember(instId, groupId, member);
            }
        }
    }

    private void addMember(String instId, String groupId, ScimMemberRef member) {
        UserInfo user = userInfoService.get(member.getValue(), instId);
        if (user == null) {
            throw new NotFoundException("SCIM_USER_NOT_FOUND",
                    "User was not found: " + member.getValue());
        }
        GroupMember stored = groupMemberService.findOne(MEMBER_FILTER,
                new Object[]{groupId, user.getId(), instId}, MEMBER_FILTER_TYPES);
        if (stored != null) {
            return;
        }
        GroupMember groupMember = new GroupMember(groupId, member.getDisplay(), user.getId(),
                user.getDisplayName(), DEFAULT_MEMBER_TYPE, instId);
        groupMember.setId(WebContext.genId());
        try {
            if (groupMemberService.insert(groupMember)) {
                return;
            }
        } catch (DataIntegrityViolationException exception) {
            // The membership unique key already holds this member, so a retried add is a conflict.
            throw new ConflictException("SCIM_GROUP_MEMBER_CONFLICT",
                    "Group member already exists: " + member.getValue(), exception);
        }
        throw new ValidationException("SCIM_GROUP_MEMBER_CREATE_FAILED",
                "Group member could not be added: " + member.getValue());
    }

    private void deleteMember(String instId, String groupId, String userId) {
        GroupMember member = groupMemberService.findOne(MEMBER_FILTER,
                new Object[]{groupId, userId, instId}, MEMBER_FILTER_TYPES);
        if (member != null && !groupMemberService.delete(member.getId(), instId)) {
            throw new ValidationException("SCIM_GROUP_MEMBER_DELETE_FAILED",
                    "Group member could not be removed: " + userId);
        }
    }

    private static ScimGroup toScimGroup(Groups group, Set<ScimMemberRef> members) {
        ScimGroup scimGroup = new ScimGroup();
        scimGroup.setId(group.getId());
        scimGroup.setExternalId(group.getId());
        scimGroup.setDisplayName(group.getGroupName());
        if (members != null && !members.isEmpty()) {
            scimGroup.setMembers(members);
        }
        ScimMeta meta = new ScimMeta("Group");
        if (group.getCreatedDate() != null) {
            meta.setCreated(group.getCreatedDate());
        }
        if (group.getModifiedDate() != null) {
            meta.setLastModified(group.getModifiedDate());
        }
        scimGroup.setMeta(meta);
        return scimGroup;
    }

    private static Groups toGroup(ScimGroup scimGroup) {
        Groups group = new Groups();
        group.setId(scimGroup.getId());
        group.setGroupName(scimGroup.getDisplayName());
        return group;
    }
}