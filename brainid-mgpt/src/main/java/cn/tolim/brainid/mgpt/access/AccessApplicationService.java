package cn.tolim.brainid.mgpt.access;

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

    public AccessApplicationService(AccessService accessService,
                                    AccessMapper accessMapper,
                                    AppsService appsService,
                                    GroupsService groupsService,
                                    HistorySystemLogsService systemLogsService,
                                    AdminDtoMapper dtoMapper) {
        this.accessService = accessService;
        this.accessMapper = accessMapper;
        this.appsService = appsService;
        this.groupsService = groupsService;
        this.systemLogsService = systemLogsService;
        this.dtoMapper = dtoMapper;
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
        List<String> appIds = Arrays.stream(request.appId().split(","))
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .toList();
        if (appIds.isEmpty()) {
            throw new ValidationException("ACCESS_APP_REQUIRED",
                    "At least one appId is required");
        }
        for (String appId : appIds) {
            Apps app = appsService.get(appId);
            if (app == null || !currentUser.getInstId().equals(app.getInstId())) {
                throw new NotFoundException("APPLICATION_NOT_FOUND",
                        "Application was not found: " + appId);
            }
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
        return PageResult.from(
                accessService.fetchPageResults(mapperId, filter),
                source -> {
                    source.transIconBase64();
                    return dtoMapper.view(source, AccessViews.AccessView.class);
                });
    }
}