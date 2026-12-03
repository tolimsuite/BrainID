package cn.tolim.brainid.mgpt.group;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsAct;
import cn.tolim.brainid.communal.core.constant.auth.ConstsActResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsEntryType;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class GroupApplicationService {

    private static final List<String> PROTECTED_GROUP_IDS =
            List.of("ROLE_ALL_USER", "ROLE_ADMINISTRATORS", "-1");

    private final GroupsService groupsService;
    private final HistorySystemLogsService systemLogs;
    private final AuthorizationVersionService versionService;
    private final AdminDtoMapper dtoMapper;

    public GroupApplicationService(GroupsService groupsService,
                                   HistorySystemLogsService systemLogs,
                                   AuthorizationVersionService versionService,
                                   AdminDtoMapper dtoMapper) {
        this.groupsService = groupsService;
        this.systemLogs = systemLogs;
        this.versionService = versionService;
        this.dtoMapper = dtoMapper;
    }

    @Transactional(readOnly = true)
    public PageResult<GroupView> fetch(GroupQuery query, UserInfo currentUser) {
        Groups entity = toEntity(query, currentUser);
        JpaPageResults<Groups> results = groupsService.fetchPageResults(entity);
        return PageResult.from(results, this::view);
    }

    @Transactional(readOnly = true)
    public boolean exists(GroupQuery query, UserInfo currentUser) {
        return !groupsService.query(toEntity(query, currentUser)).isEmpty();
    }

    @Transactional(readOnly = true)
    public GroupView get(String id, UserInfo currentUser) {
        Groups group = requireGroup(id, currentUser);
        return view(group);
    }

    private Groups requireGroup(String id, UserInfo currentUser) {
        Groups group = groupsService.get(id, currentUser.getInstId());
        if (group == null) {
            throw new NotFoundException("GROUP_NOT_FOUND", "Group was not found: " + id);
        }
        return group;
    }

    @Transactional
    public void create(GroupView request, UserInfo currentUser) {
        Groups group = entity(request);
        group.setInstId(currentUser.getInstId());
        group.setId(WebContext.genId());
        if (StringUtils.isBlank(group.getGroupCode())) {
            group.setGroupCode(group.getId());
        }
        if (StringUtils.isBlank(group.getCategory())) {
            group.setCategory(Groups.Category.STATIC);
        }
        if (!groupsService.insert(group)) {
            throw new ValidationException("GROUP_CREATE_FAILED", "Group could not be created");
        }
        groupsService.refreshDynamicGroups(group);
        versionService.bumpTenant(currentUser.getInstId());
        systemLogs.insert(ConstsEntryType.ROLE, group, ConstsAct.CREATE,
                ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public void update(GroupView request, UserInfo currentUser) {
        Groups existing = requireGroup(request.id(), currentUser);
        Groups group = entity(request);
        if (StringUtils.isBlank(group.getCategory())) {
            group.setCategory(existing.getCategory());
        }
        if ("ROLE_ALL_USER".equalsIgnoreCase(group.getId())) {
            group.setDefaultAllUser();
        }
        group.setInstId(currentUser.getInstId());
        if (!groupsService.update(group)) {
            throw new ValidationException("GROUP_UPDATE_FAILED", "Group could not be updated");
        }
        groupsService.refreshDynamicGroups(group);
        versionService.bumpTenant(currentUser.getInstId());
        systemLogs.insert(ConstsEntryType.ROLE, group, ConstsAct.UPDATE,
                ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public void delete(List<String> ids, UserInfo currentUser) {
        List<String> deletable = new ArrayList<>();
        for (String id : ids) {
            Groups group = requireGroup(id, currentUser);
            if (isProtected(group)) {
                continue;
            }
            deletable.add(id);
        }
        for (String id : deletable) {
            if (!groupsService.deleteById(id, currentUser.getInstId())) {
                throw new ValidationException("GROUP_DELETE_FAILED",
                        "Groups could not be deleted");
            }
        }
        versionService.bumpTenant(currentUser.getInstId());
        systemLogs.insert(ConstsEntryType.ROLE, deletable, ConstsAct.DELETE,
                ConstsActResult.SUCCESS, currentUser);
    }

    private Groups toEntity(GroupQuery query, UserInfo currentUser) {
        Groups group = new Groups();
        group.setId(query.id());
        group.setGroupName(query.groupName());
        group.setCategory(query.category());
        if (query.name() != null && query.groupName() == null) {
            group.setGroupName(query.name());
        }
        group.setInstId(currentUser.getInstId());
        if (query.pageNumber() != null) {
            group.setPageNumber(query.pageNumber());
        }
        if (query.pageSize() != null) {
            group.setPageSize(query.pageSize());
        } else if (query.rows() != null) {
            group.setRows(query.rows());
        }
        if (query.startRow() != null) {
            group.setStartRow(query.startRow());
        }
        group.setSortKey(query.sortKey());
        group.setSortOrder(query.sortOrder());
        return group;
    }

    private Groups entity(GroupView view) {
        return dtoMapper.entity(view, Groups.class);
    }

    private GroupView view(Groups group) {
        return dtoMapper.view(group, GroupView.class);
    }

    private boolean isProtected(Groups group) {
        return PROTECTED_GROUP_IDS.stream().anyMatch(value ->
                value.equalsIgnoreCase(group.getId())
                        || value.equalsIgnoreCase(group.getGroupCode()));
    }
}
