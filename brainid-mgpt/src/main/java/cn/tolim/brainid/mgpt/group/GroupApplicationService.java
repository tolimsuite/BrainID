package cn.tolim.brainid.mgpt.group;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsAct;
import cn.tolim.brainid.communal.core.constant.auth.ConstsActResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsEntryType;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.ActorResolver;
import cn.tolim.brainid.communal.data.eventsourcing.group.GroupChange;
import cn.tolim.brainid.communal.data.eventsourcing.group.GroupCommandService;
import cn.tolim.brainid.communal.data.eventsourcing.group.GroupState;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.tree.GroupTreeRepository;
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
    private final GroupTreeRepository groupTreeRepository;
    private final HistorySystemLogsService systemLogs;
    private final AdminDtoMapper dtoMapper;
    private final GroupCommandService groupCommandService;
    private final ActorResolver actorResolver;

    public GroupApplicationService(GroupsService groupsService,
                                   GroupTreeRepository groupTreeRepository,
                                   HistorySystemLogsService systemLogs,
                                   AdminDtoMapper dtoMapper,
                                   GroupCommandService groupCommandService,
                                   ActorResolver actorResolver) {
        this.groupsService = groupsService;
        this.groupTreeRepository = groupTreeRepository;
        this.systemLogs = systemLogs;
        this.dtoMapper = dtoMapper;
        this.groupCommandService = groupCommandService;
        this.actorResolver = actorResolver;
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

    @Transactional(readOnly = true)
    public List<GroupTreeNode> tree(UserInfo currentUser) {
        return GroupTree.forest(groupTreeRepository.listByInst(currentUser.getInstId()));
    }

    private Groups requireGroup(String id, UserInfo currentUser) {
        Groups group = groupsService.get(id, currentUser.getInstId());
        if (group == null) {
            throw new NotFoundException("GROUP_NOT_FOUND", "Group was not found: " + id);
        }
        return group;
    }

    private Groups requireParent(String parentId, UserInfo currentUser) {
        if (StringUtils.isBlank(parentId)) {
            return null;
        }
        Groups parent = groupsService.get(parentId, currentUser.getInstId());
        if (parent == null) {
            throw new ValidationException("GROUP_PARENT_NOT_FOUND",
                    "Parent group was not found: " + parentId);
        }
        return parent;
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
        Groups parent = requireParent(request.parentId(), currentUser);
        group.setParentId(parent == null ? null : parent.getId());
        group.setCodePath(parent == null
                ? GroupTree.rootPath(group.getId())
                : GroupTree.childPath(GroupTree.currentPath(parent), group.getId()));
        groupCommandService.create(currentUser.getInstId(), GroupState.from(group),
                actorResolver.resolve());
        groupsService.refreshDynamicGroups(group);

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
        Groups parent = requireParent(effectiveParentId(request, existing), currentUser);
        if (parent != null && GroupTree.isSelfOrDescendant(parent, existing)) {
            throw new ValidationException("GROUP_PARENT_INVALID",
                    "A group cannot be moved under itself or its descendants: " + existing.getId());
        }
        String previousCodePath = GroupTree.currentPath(existing);
        String codePath = parent == null
                ? GroupTree.rootPath(existing.getId())
                : GroupTree.childPath(GroupTree.currentPath(parent), existing.getId());
        group.setInstId(currentUser.getInstId());
        group.setParentId(parent == null ? null : parent.getId());
        group.setCodePath(codePath);
        keepStoredValues(group, existing);
        groupCommandService.update(currentUser.getInstId(),
                new GroupChange(GroupState.from(existing), GroupState.from(group)),
                descendantsToRebase(currentUser.getInstId(), existing, previousCodePath, codePath),
                actorResolver.resolve());
        groupsService.refreshDynamicGroups(group);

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
            if (groupTreeRepository.hasChildren(currentUser.getInstId(), id)) {
                throw new ValidationException("GROUP_HAS_CHILDREN",
                        "Group has child groups and cannot be deleted: " + id);
            }
            deletable.add(id);
        }
        Actor actor = actorResolver.resolve();
        for (String id : deletable) {
            groupCommandService.delete(currentUser.getInstId(), id, actor);
        }

        systemLogs.insert(ConstsEntryType.ROLE, deletable, ConstsAct.DELETE,
                ConstsActResult.SUCCESS, currentUser);
    }

    // A null parentId means the field was omitted; a blank value moves the group to the root.
    private static String effectiveParentId(GroupView request, Groups existing) {
        return request.parentId() == null ? existing.getParentId() : request.parentId();
    }

    // A request that omits a field keeps the stored value, matching the previous partial row update.
    private static void keepStoredValues(Groups group, Groups existing) {
        if (group.getGroupCode() == null) {
            group.setGroupCode(existing.getGroupCode());
        }
        if (group.getGroupName() == null) {
            group.setGroupName(existing.getGroupName());
        }
        if (group.getOrgIdsList() == null) {
            group.setOrgIdsList(existing.getOrgIdsList());
        }
        if (group.getDescription() == null) {
            group.setDescription(existing.getDescription());
        }
        // The request record reports an omitted status as 0, which is not a valid stored status.
        if (group.getStatus() == 0) {
            group.setStatus(existing.getStatus());
        }
        // The management UI never edits this built-in marker, so an omitted flag keeps it.
        if (group.getIsdefault() == 0) {
            group.setIsdefault(existing.getIsdefault());
        }
    }

    private List<GroupChange> descendantsToRebase(String instId, Groups existing,
                                                  String previousCodePath, String codePath) {
        if (previousCodePath.equals(codePath)) {
            return List.of();
        }
        return descendantChanges(instId, existing, previousCodePath, codePath);
    }

    private List<GroupChange> descendantChanges(String instId, Groups existing,
                                                String previousCodePath, String codePath) {
        List<GroupChange> changes = new ArrayList<>();
        for (Groups candidate : groupTreeRepository.listByInst(instId)) {
            if (candidate.getId().equals(existing.getId())) {
                continue;
            }
            String storedPath = GroupTree.currentPath(candidate);
            if (!storedPath.startsWith(previousCodePath)) {
                continue;
            }
            // Descendants keep their relative suffix while the moved prefix is replaced.
            String rebasedPath = codePath + storedPath.substring(previousCodePath.length());
            if (rebasedPath.equals(storedPath)) {
                continue;
            }
            changes.add(new GroupChange(GroupState.from(candidate),
                    GroupState.from(candidate).withCodePath(rebasedPath)));
        }
        return changes;
    }

    private Groups toEntity(GroupQuery query, UserInfo currentUser) {
        Groups group = new Groups();
        group.setId(query.id());
        group.setGroupName(query.groupName());
        group.setCategory(query.category());
        group.setParentId(query.parentId());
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
