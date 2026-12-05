package cn.tolim.brainid.mgpt.access;

import cn.tolim.brainid.mgpt.authorization.ConsoleScopeGuard;
import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsAct;
import cn.tolim.brainid.communal.core.constant.auth.ConstsActResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsEntryType;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.access.entity.Access;
import cn.tolim.brainid.communal.data.access.mapper.AccessMapper;
import cn.tolim.brainid.communal.data.access.service.AccessService;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

@Service
public class AccessApplicationService {

    private final AccessService accessService;
    private final AccessMapper accessMapper;
    private final AppsService appsService;
    private final GroupsService groupsService;
    private final HistorySystemLogsService systemLogsService;
    private final AdminDtoMapper dtoMapper;
    private final ConsoleScopeGuard scopeGuard;

    public AccessApplicationService(AccessService accessService,
                                    AccessMapper accessMapper,
                                    AppsService appsService,
                                    GroupsService groupsService,
                                    HistorySystemLogsService systemLogsService,
                                    AdminDtoMapper dtoMapper,
                                    ConsoleScopeGuard scopeGuard) {
        this.accessService = accessService;
        this.accessMapper = accessMapper;
        this.appsService = appsService;
        this.groupsService = groupsService;
        this.systemLogsService = systemLogsService;
        this.dtoMapper = dtoMapper;
        this.scopeGuard = scopeGuard;
    }

    public PageResult<AccessViews.AccessView> appsInGroup(
            AccessViews.AccessQuery query, UserInfo currentUser) {
        return page("appsInGroup", query, currentUser);
    }

    public PageResult<AccessViews.AccessView> appsNotInGroup(
            AccessViews.AccessQuery query, UserInfo currentUser) {
        return page("appsNotInGroup", query, currentUser);
    }

    @Transactional
    public void add(AccessViews.AccessRequest request, UserInfo currentUser) {
        if (StringUtils.isBlank(request.groupId())) {
            throw new ValidationException("ACCESS_GROUP_REQUIRED", "groupId is required");
        }
        if (StringUtils.isBlank(request.appId())) {
            throw new ValidationException("ACCESS_INPUT_REQUIRED", "appId is required");
        }
        Groups group = groupsService.get(request.groupId(), currentUser.getInstId());
        if (group == null) {
            throw new NotFoundException("GROUP_NOT_FOUND",
                    "Group was not found: " + request.groupId());
        }
        scopeGuard.requireGroupScope(currentUser, group);
        List<String> appIds = Arrays.stream(request.appId().split(","))
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .toList();
        if (appIds.isEmpty()) {
            throw new ValidationException("ACCESS_APP_REQUIRED",
                    "At least one appId is required");
        }
        for (String appId : appIds) {
            Apps app = requireApplication(appId, currentUser);
            Access access = new Access();
            access.setId(access.generateId());
            access.setGroupId(group.getId());
            access.setGroupName(group.getGroupName());
            access.setAppId(appId);
            access.setAppName(app.getAppName());
            access.setInstId(currentUser.getInstId());
            try {
                if (!accessService.insert(access)) {
                    throw new ConflictException("ACCESS_CREATE_FAILED",
                            "Unable to add the application access");
                }
            } catch (DuplicateKeyException exception) {
                throw new ConflictException("ACCESS_ALREADY_EXISTS",
                        "The application access already exists");
            }
        }
        systemLogsService.insert(ConstsEntryType.APPLICATION, appIds,
                ConstsAct.UPDATE, ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public void delete(List<String> ids, UserInfo currentUser) {
        for (String id : ids) {
            Access access = accessService.get(id);
            if (access == null
                    || !currentUser.getInstId().equals(access.getInstId())) {
                throw new NotFoundException("ACCESS_NOT_FOUND",
                        "Application access was not found: " + id);
            }
            requireAccessScope(access, currentUser);
        }
        for (String id : ids) {
            if (accessMapper.deleteAccess(id, currentUser.getInstId()) != 1) {
                throw new ConflictException("ACCESS_DELETE_FAILED",
                        "Unable to delete application access: " + id);
            }
        }
        systemLogsService.insert(ConstsEntryType.APPLICATION, ids,
                ConstsAct.DELETE, ConstsActResult.SUCCESS, currentUser);
    }

    private PageResult<AccessViews.AccessView> page(
            String mapperId,
            AccessViews.AccessQuery query,
            UserInfo currentUser) {
        Access filter = new Access();
        filter.setId(query.id());
        filter.setGroupId(query.groupId());
        filter.setGroupName(query.groupName());
        filter.setAppId(query.appId());
        filter.setAppName(query.appName());
        if (query.pageNumber() != null) {
            filter.setPageNumber(query.pageNumber());
        }
        if (query.pageSize() != null) {
            filter.setPageSize(query.pageSize());
        }
        if (query.sortKey() != null) {
            filter.setSortKey(query.sortKey());
        }
        if (query.sortOrder() != null) {
            filter.setSortOrder(query.sortOrder());
        }
        if (query.rows() != null) {
            filter.setRows(query.rows());
        }
        if (query.startRow() != null) {
            filter.setStartRow(query.startRow());
        }
        filter.setInstId(currentUser.getInstId());
        requireFilterScope(query, currentUser);
        JpaPageResults<Access> results = accessService.fetchPageResults(mapperId, filter);
        if (scopeGuard.isInstanceAdmin(currentUser)) {
            return PageResult.from(results, this::view);
        }
        List<AccessViews.AccessView> rows = results.getRows().stream()
                .filter(source -> canManage(source, currentUser))
                .map(this::view)
                .toList();
        return new PageResult<>(results.getPage(), results.getTotal(),
                results.getTotalPage(), results.getRecords(), rows);
    }

    // An explicit filter targets one application or group, so an out-of-scope target is denied.
    private void requireFilterScope(AccessViews.AccessQuery query, UserInfo currentUser) {
        if (scopeGuard.isInstanceAdmin(currentUser)) {
            return;
        }
        if (StringUtils.isNotBlank(query.appId())) {
            requireApplication(query.appId(), currentUser);
        }
        if (StringUtils.isNotBlank(query.groupId())) {
            Groups group = groupsService.get(query.groupId(), currentUser.getInstId());
            if (group == null) {
                throw new NotFoundException("GROUP_NOT_FOUND",
                        "Group was not found: " + query.groupId());
            }
            scopeGuard.requireGroupScope(currentUser, group);
        }
    }

    private void requireAccessScope(Access access, UserInfo currentUser) {
        if (scopeGuard.isInstanceAdmin(currentUser)) {
            return;
        }
        requireApplication(access.getAppId(), currentUser);
        if (StringUtils.isBlank(access.getGroupId())) {
            throw new NotFoundException("GROUP_NOT_FOUND",
                    "Group was not found for application access: " + access.getId());
        }
        Groups group = groupsService.get(access.getGroupId(), currentUser.getInstId());
        if (group == null) {
            throw new NotFoundException("GROUP_NOT_FOUND",
                    "Group was not found: " + access.getGroupId());
        }
        scopeGuard.requireGroupScope(currentUser, group);
    }

    private boolean canManage(Access access, UserInfo currentUser) {
        Apps app = appsService.get(access.getAppId());
        if (app == null || !currentUser.getInstId().equals(app.getInstId())
                || !scopeGuard.canAccessApplication(currentUser, app)) {
            return false;
        }
        // Candidate application rows have no group, so only the application scope applies to them.
        if (StringUtils.isBlank(access.getGroupId())) {
            return true;
        }
        Groups group = groupsService.get(access.getGroupId(), currentUser.getInstId());
        return group != null && scopeGuard.canAccessGroup(currentUser, group);
    }

    private Apps requireApplication(String appId, UserInfo currentUser) {
        Apps app = appsService.get(appId);
        if (app == null || !currentUser.getInstId().equals(app.getInstId())) {
            throw new NotFoundException("APPLICATION_NOT_FOUND",
                    "Application was not found: " + appId);
        }
        scopeGuard.requireApplicationScope(currentUser, app);
        return app;
    }

    private AccessViews.AccessView view(Access source) {
        source.transIconBase64();
        return dtoMapper.view(source, AccessViews.AccessView.class);
    }
}
