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
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class AccessApplicationService {

    private final AccessService accessService;
    private final AccessMapper accessMapper;
    private final AppsService appsService;
    private final GroupsService groupsService;
    private final UserInfoService userInfoService;
    private final OrganizationsService organizationsService;
    private final AuthorizationVersionService versionService;
    private final HistorySystemLogsService systemLogsService;
    private final AdminDtoMapper dtoMapper;

    public AccessApplicationService(AccessService accessService,
                                    AccessMapper accessMapper,
                                    AppsService appsService,
                                    GroupsService groupsService,
                                    UserInfoService userInfoService,
                                    OrganizationsService organizationsService,
                                    AuthorizationVersionService versionService,
                                    HistorySystemLogsService systemLogsService,
                                    AdminDtoMapper dtoMapper) {
        this.accessService = accessService;
        this.accessMapper = accessMapper;
        this.appsService = appsService;
        this.groupsService = groupsService;
        this.userInfoService = userInfoService;
        this.organizationsService = organizationsService;
        this.versionService = versionService;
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
        if (StringUtils.isBlank(request.appId())) {
            throw new ValidationException("ACCESS_INPUT_REQUIRED",
                    "appId is required");
        }
        List<String> appIds = Arrays.stream(request.appId().split(","))
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .toList();
        if (appIds.isEmpty()) {
            throw new ValidationException("ACCESS_APP_REQUIRED",
                    "At least one appId is required");
        }
        AccessSubject subject = resolveSubject(request, currentUser);
        for (String appId : appIds) {
            Apps app = appsService.get(appId);
            if (app == null || !currentUser.getInstId().equals(app.getInstId())) {
                throw new NotFoundException("APPLICATION_NOT_FOUND",
                        "Application was not found: " + appId);
            }
            Access access = new Access();
            access.setId(access.generateId());
            access.setSubjectType(subject.type());
            access.setSubjectId(subject.id());
            access.setIncludeDescendants(subject.includeDescendants());
            if ("GROUP".equals(subject.type())) {
                access.setGroupId(subject.id());
                access.setGroupName(subject.name());
            }
            access.setAppId(appId);
            access.setAppName(app.getAppName());
            access.setInstId(currentUser.getInstId());
            access.setStatus(1);
            try {
                if (!accessService.insert(access)) {
                    throw new ConflictException("ACCESS_CREATE_FAILED",
                            "Unable to add the application access");
                }
            } catch (DuplicateKeyException exception) {
                throw new ConflictException("ACCESS_ALREADY_EXISTS",
                        "The application access already exists");
            }
            versionService.bumpApp(currentUser.getInstId(), appId);
        }
        systemLogsService.insert(ConstsEntryType.APPLICATION, appIds,
                ConstsAct.UPDATE, ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public void delete(List<String> ids, UserInfo currentUser) {
        Set<String> appIds = new LinkedHashSet<>();
        for (String id : ids) {
            Access access = accessService.get(id);
            if (access == null
                    || !currentUser.getInstId().equals(access.getInstId())) {
                throw new NotFoundException("ACCESS_NOT_FOUND",
                        "Application access was not found: " + id);
            }
            appIds.add(access.getAppId());
        }
        for (String id : ids) {
            if (accessMapper.deleteAccess(id, currentUser.getInstId()) != 1) {
                throw new ConflictException("ACCESS_DELETE_FAILED",
                        "Unable to delete application access: " + id);
            }
        }
        for (String appId : appIds) {
            versionService.bumpApp(currentUser.getInstId(), appId);
        }
        systemLogsService.insert(ConstsEntryType.APPLICATION, ids,
                ConstsAct.DELETE, ConstsActResult.SUCCESS, currentUser);
    }

    private AccessSubject resolveSubject(AccessViews.AccessRequest request,
                                         UserInfo currentUser) {
        String type = StringUtils.isBlank(request.subjectType())
                ? "GROUP" : request.subjectType().trim().toUpperCase(Locale.ROOT);
        String subjectId = StringUtils.isBlank(request.subjectId())
                ? ("GROUP".equals(type) ? request.groupId() : null)
                : request.subjectId();
        boolean includeDescendants = Boolean.TRUE.equals(request.includeDescendants());
        if (includeDescendants && !"ORG".equals(type)) {
            throw new ValidationException("ACCESS_DESCENDANTS_UNSUPPORTED",
                    "includeDescendants is only supported for ORG subjects");
        }
        return switch (type) {
            case "ALL" -> {
                if (StringUtils.isNotBlank(request.groupId())
                        || StringUtils.isNotBlank(request.subjectId())
                        && !"*".equals(request.subjectId())) {
                    throw new ValidationException("ACCESS_ALL_SUBJECT_INVALID",
                            "ALL subjects must not specify a subject id");
                }
                yield new AccessSubject(type, "*", null, 0);
            }
            case "GROUP" -> {
                if (StringUtils.isBlank(subjectId)) {
                    throw new ValidationException("ACCESS_SUBJECT_REQUIRED",
                            "groupId or subjectId is required for GROUP subjects");
                }
                Groups group = groupsService.get(subjectId, currentUser.getInstId());
                if (group == null) {
                    throw new NotFoundException("GROUP_NOT_FOUND",
                            "Group was not found: " + subjectId);
                }
                yield new AccessSubject(type, subjectId, group.getGroupName(), 0);
            }
            case "USER" -> {
                if (StringUtils.isBlank(subjectId)
                        || userInfoService.get(subjectId, currentUser.getInstId()) == null) {
                    throw new NotFoundException("USER_NOT_FOUND",
                            "User was not found: " + subjectId);
                }
                yield new AccessSubject(type, subjectId, null, 0);
            }
            case "ORG" -> {
                Organizations organization = StringUtils.isBlank(subjectId)
                        ? null : organizationsService.get(subjectId, currentUser.getInstId());
                if (organization == null) {
                    throw new NotFoundException("ORGANIZATION_NOT_FOUND",
                            "Organization was not found: " + subjectId);
                }
                yield new AccessSubject(type, subjectId, organization.getOrgName(),
                        includeDescendants ? 1 : 0);
            }
            default -> throw new ValidationException("ACCESS_SUBJECT_TYPE_INVALID",
                    "subjectType must be ALL, GROUP, USER, or ORG: " + type);
        };
    }

    private PageResult<AccessViews.AccessView> page(
            String mapperId,
            AccessViews.AccessQuery query,
            UserInfo currentUser) {
        QuerySubject subject = normalizeQuerySubject(query);
        Access filter = new Access();
        filter.setId(query.id());
        filter.setGroupId(subject.groupId());
        filter.setSubjectType(subject.subjectType());
        filter.setSubjectId(subject.subjectId());
        filter.setIncludeDescendants(subject.includeDescendants());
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

    private QuerySubject normalizeQuerySubject(AccessViews.AccessQuery query) {
        String type = StringUtils.trimToNull(query.subjectType());
        String subjectId = StringUtils.trimToNull(query.subjectId());
        String groupId = StringUtils.trimToNull(query.groupId());
        boolean includeDescendants = Boolean.TRUE.equals(query.includeDescendants());
        if (type == null) {
            if (subjectId != null) {
                throw new ValidationException("ACCESS_SUBJECT_TYPE_REQUIRED",
                        "subjectType is required when subjectId is provided");
            }
            if (includeDescendants) {
                throw new ValidationException("ACCESS_SUBJECT_TYPE_REQUIRED",
                        "subjectType is required when includeDescendants is true");
            }
            if (groupId == null) {
                return new QuerySubject(null, null, null, 0);
            }
            type = "GROUP";
        } else {
            type = type.toUpperCase(Locale.ROOT);
        }
        return switch (type) {
            case "ALL" -> {
                if (groupId != null) {
                    throw new ValidationException("ACCESS_QUERY_SUBJECT_CONFLICT",
                            "ALL subjects must not specify groupId");
                }
                if (subjectId != null && !"*".equals(subjectId)) {
                    throw new ValidationException("ACCESS_ALL_SUBJECT_INVALID",
                            "ALL subjects must use '*' as subjectId");
                }
                if (includeDescendants) {
                    throw new ValidationException("ACCESS_DESCENDANTS_UNSUPPORTED",
                            "includeDescendants is only supported for ORG subjects");
                }
                yield new QuerySubject("ALL", "*", null, 0);
            }
            case "GROUP" -> {
                if (groupId != null && subjectId != null
                        && !groupId.equals(subjectId)) {
                    throw new ValidationException("ACCESS_QUERY_SUBJECT_CONFLICT",
                            "groupId and subjectId must match for GROUP subjects");
                }
                String resolvedId = subjectId == null ? groupId : subjectId;
                if (resolvedId == null) {
                    throw new ValidationException("ACCESS_SUBJECT_REQUIRED",
                            "groupId or subjectId is required for GROUP subjects");
                }
                if (includeDescendants) {
                    throw new ValidationException("ACCESS_DESCENDANTS_UNSUPPORTED",
                            "includeDescendants is only supported for ORG subjects");
                }
                yield new QuerySubject("GROUP", resolvedId, resolvedId, 0);
            }
            case "USER" -> {
                if (groupId != null) {
                    throw new ValidationException("ACCESS_QUERY_SUBJECT_CONFLICT",
                            "USER subjects must not specify groupId");
                }
                if (subjectId == null) {
                    throw new ValidationException("ACCESS_SUBJECT_REQUIRED",
                            "subjectId is required for USER subjects");
                }
                if (includeDescendants) {
                    throw new ValidationException("ACCESS_DESCENDANTS_UNSUPPORTED",
                            "includeDescendants is only supported for ORG subjects");
                }
                yield new QuerySubject("USER", subjectId, null, 0);
            }
            case "ORG" -> {
                if (groupId != null) {
                    throw new ValidationException("ACCESS_QUERY_SUBJECT_CONFLICT",
                            "ORG subjects must not specify groupId");
                }
                if (subjectId == null) {
                    throw new ValidationException("ACCESS_SUBJECT_REQUIRED",
                            "subjectId is required for ORG subjects");
                }
                yield new QuerySubject(
                        "ORG", subjectId, null, includeDescendants ? 1 : 0);
            }
            default -> throw new ValidationException("ACCESS_SUBJECT_TYPE_INVALID",
                    "subjectType must be ALL, GROUP, USER, or ORG: " + type);
        };
    }

    private record QuerySubject(
            String subjectType,
            String subjectId,
            String groupId,
            int includeDescendants) {
    }

    private record AccessSubject(
            String type,
            String id,
            String name,
            int includeDescendants) {
    }
}
