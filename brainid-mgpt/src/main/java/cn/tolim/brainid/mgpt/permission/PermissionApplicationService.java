package cn.tolim.brainid.mgpt.permission;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsAct;
import cn.tolim.brainid.communal.core.constant.auth.ConstsActResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsEntryType;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import cn.tolim.brainid.communal.data.permissions.RoleTree;
import cn.tolim.brainid.communal.data.permissions.entity.Permission;
import cn.tolim.brainid.communal.data.permissions.entity.PermissionRole;
import cn.tolim.brainid.communal.data.permissions.entity.Resources;
import cn.tolim.brainid.communal.data.permissions.entity.RoleMember;
import cn.tolim.brainid.communal.data.permissions.entity.RoleMemberType;
import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.permissions.service.PermissionRoleService;
import cn.tolim.brainid.communal.data.permissions.service.PermissionService;
import cn.tolim.brainid.communal.data.permissions.service.ResourcesService;
import cn.tolim.brainid.communal.data.permissions.service.RoleMemberService;
import cn.tolim.brainid.communal.data.permissions.service.RolesService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class PermissionApplicationService {

    private static final List<String> PROTECTED_ROLE_IDS =
            List.of("ROLE_ALL_USER", "ROLE_ADMINISTRATORS", "-1");
    private static final Pattern PERMISSION_PATTERN =
            Pattern.compile("^[a-z][a-z0-9_.:-]{1,199}$");

    private final PermissionService permissionService;
    private final PermissionRoleService permissionRoleService;
    private final AppsService appsService;
    private final GroupsService groupsService;
    private final ResourcesService resourcesService;
    private final RoleMemberService roleMemberService;
    private final RolesService rolesService;
    private final UserInfoService userInfoService;
    private final HistorySystemLogsService systemLogsService;
    private final AdminDtoMapper dtoMapper;

    public PermissionApplicationService(
            PermissionService permissionService,
            PermissionRoleService permissionRoleService,
            AppsService appsService,
            GroupsService groupsService,
            ResourcesService resourcesService,
            RoleMemberService roleMemberService,
            RolesService rolesService,
            UserInfoService userInfoService,
            HistorySystemLogsService systemLogsService,
            AdminDtoMapper dtoMapper) {
        this.permissionService = permissionService;
        this.permissionRoleService = permissionRoleService;
        this.appsService = appsService;
        this.groupsService = groupsService;
        this.resourcesService = resourcesService;
        this.roleMemberService = roleMemberService;
        this.rolesService = rolesService;
        this.userInfoService = userInfoService;
        this.systemLogsService = systemLogsService;
        this.dtoMapper = dtoMapper;
    }

    @Transactional
    public void updatePermissions(PermissionViews.PermissionRequest request,
                                  UserInfo currentUser) {
        requireAppAndGroup(request.appId(), request.groupId(), currentUser);
        List<Permission> existing = permissionService.queryGroupPrivileges(
                new Permission(request.appId(), request.groupId(),
                        currentUser.getInstId()));
        Map<String, String> existingByUniqueId = new HashMap<>();
        for (Permission permission : existing) {
            existingByUniqueId.put(permission.getUniqueId(), permission.getId());
        }

        List<String> resourceIds = split(request.resourceId());
        requireResourcesInApp(resourceIds, request.appId(), currentUser);
        List<Permission> additions = new ArrayList<>();
        Map<String, Boolean> requested = new HashMap<>();
        for (String resourceId : resourceIds) {
            Permission permission = new Permission(
                    currentUser.getInstId(),
                    request.appId(),
                    request.groupId(),
                    resourceId,
                    currentUser.getInstId());
            permission.setId(permission.generateId());
            requested.put(permission.getUniqueId(), Boolean.TRUE);
            if (!request.appId().equalsIgnoreCase(resourceId)
                    && !existingByUniqueId.containsKey(permission.getUniqueId())) {
                additions.add(permission);
            }
        }

        List<Permission> removals = new ArrayList<>();
        for (Permission permission : existing) {
            if (!requested.containsKey(permission.getUniqueId())) {
                removals.add(permission);
            }
        }
        if (!removals.isEmpty()) {
            permissionService.deleteGroupPrivileges(removals);
        }
        if (!additions.isEmpty()) {
            requireSaved(permissionService.insertGroupPrivileges(additions),
                    "PERMISSION_UPDATE_FAILED");
        }

    }

    public List<PermissionViews.PermissionView> permissions(
            String appId, String groupId, UserInfo currentUser) {
        requireAppAndGroup(appId, groupId, currentUser);
        return permissionService.queryGroupPrivileges(
                        new Permission(appId, groupId, currentUser.getInstId()))
                .stream()
                .map(source -> dtoMapper.view(
                        source, PermissionViews.PermissionView.class))
                .toList();
    }

    @Transactional
    public void updatePermissionRoles(PermissionViews.PermissionRoleRequest request,
                                      UserInfo currentUser) {
        if (StringUtils.isBlank(request.appId())
                || StringUtils.isBlank(request.roleId())) {
            throw new ValidationException("PERMISSION_ROLE_INPUT_REQUIRED",
                    "appId and roleId are required");
        }
        requireApp(request.appId(), currentUser);
        requireRole(request.roleId(), currentUser);
        List<PermissionRole> existing = permissionRoleService.queryPermissionRoles(
                new PermissionRole(request.appId(), request.roleId(),
                        currentUser.getInstId()));
        Map<String, String> existingByUniqueId = new HashMap<>();
        for (PermissionRole permissionRole : existing) {
            existingByUniqueId.put(permissionRole.getUniqueId(),
                    permissionRole.getId());
        }

        List<String> resourceIds = split(request.resourceId());
        requireResourcesInApp(resourceIds, request.appId(), currentUser);
        List<PermissionRole> additions = new ArrayList<>();
        Map<String, Boolean> requested = new HashMap<>();
        for (String resourceId : resourceIds) {
            PermissionRole permissionRole = new PermissionRole(
                    currentUser.getInstId(),
                    request.appId(),
                    request.roleId(),
                    resourceId,
                    currentUser.getId(),
                    currentUser.getInstId());
            permissionRole.setId(permissionRole.generateId());
            requested.put(permissionRole.getUniqueId(), Boolean.TRUE);
            if (!request.appId().equalsIgnoreCase(resourceId)
                    && !existingByUniqueId.containsKey(permissionRole.getUniqueId())) {
                additions.add(permissionRole);
            }
        }

        List<PermissionRole> removals = new ArrayList<>();
        for (PermissionRole permissionRole : existing) {
            if (!requested.containsKey(permissionRole.getUniqueId())) {
                removals.add(permissionRole);
            }
        }
        if (!removals.isEmpty()) {
            permissionRoleService.deletePermissionRoles(removals);
        }
        if (!additions.isEmpty()) {
            requireSaved(permissionRoleService.insertPermissionRoles(additions),
                    "PERMISSION_ROLE_UPDATE_FAILED");
        }

    }

    public List<PermissionViews.PermissionRoleView> permissionRoles(
            String appId, String roleId, UserInfo currentUser) {
        if (StringUtils.isBlank(appId) || StringUtils.isBlank(roleId)) {
            throw new ValidationException("PERMISSION_ROLE_INPUT_REQUIRED",
                    "appId and roleId are required");
        }
        requireApp(appId, currentUser);
        requireRole(roleId, currentUser);
        return permissionRoleService.queryPermissionRoles(
                        new PermissionRole(appId, roleId, currentUser.getInstId()))
                .stream()
                .map(source -> dtoMapper.view(
                        source, PermissionViews.PermissionRoleView.class))
                .toList();
    }

    public PageResult<PermissionViews.ResourceView> resources(
            PermissionViews.ResourceQuery query, UserInfo currentUser) {
        Resources filter = resourceFilter(query, currentUser);
        return PageResult.from(resourcesService.fetchPageResults(filter),
                source -> dtoMapper.view(source,
                        PermissionViews.ResourceView.class));
    }

    public List<PermissionViews.ResourceView> queryResources(
            PermissionViews.ResourceQuery query, UserInfo currentUser) {
        Resources filter = resourceFilter(query, currentUser);
        return resourcesService.query(filter).stream()
                .map(source -> dtoMapper.view(source,
                        PermissionViews.ResourceView.class))
                .toList();
    }

    public PermissionViews.ResourceView resource(String id, UserInfo currentUser) {
        Resources source = resourcesService.get(id, currentUser.getInstId());
        if (source == null) {
            throw new NotFoundException("RESOURCE_NOT_FOUND",
                    "Resource was not found");
        }
        return dtoMapper.view(source, PermissionViews.ResourceView.class);
    }

    @Transactional
    public void createResource(PermissionViews.ResourceView request,
                               UserInfo currentUser) {
        if (StringUtils.isBlank(request.appId())) {
            throw new ValidationException("RESOURCE_APP_REQUIRED",
                    "appId is required");
        }
        requireApp(request.appId(), currentUser);
        Resources source = dtoMapper.entity(request, Resources.class);
        source.setInstId(currentUser.getInstId());
        requireValidPermission(source, currentUser);
        if (StringUtils.isBlank(source.getStatus())) {
            source.setStatus("1");
        }
        try {
            requireSaved(resourcesService.insert(source), "RESOURCE_CREATE_FAILED");
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("RESOURCE_PERMISSION_CONFLICT",
                    "The resource permission already exists in this application");
        }

        systemLogsService.insert(ConstsEntryType.RESOURCE, source,
                ConstsAct.CREATE, ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public void updateResource(PermissionViews.ResourceView request,
                               UserInfo currentUser) {
        Resources existing = resourcesService.get(request.id(), currentUser.getInstId());
        if (existing == null) {
            throw new NotFoundException("RESOURCE_NOT_FOUND",
                    "Resource was not found");
        }
        if (StringUtils.isBlank(request.appId())) {
            throw new ValidationException("RESOURCE_APP_REQUIRED",
                    "appId is required");
        }
        if (!request.appId().equalsIgnoreCase(existing.getAppId())) {
            throw new ValidationException("RESOURCE_APP_IMMUTABLE",
                    "A resource cannot be moved to another application");
        }
        requireApp(request.appId(), currentUser);
        Resources source = dtoMapper.entity(request, Resources.class);
        source.setInstId(currentUser.getInstId());
        requireValidPermission(source, currentUser);
        try {
            requireSaved(resourcesService.update(source), "RESOURCE_UPDATE_FAILED");
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("RESOURCE_PERMISSION_CONFLICT",
                    "The resource permission already exists in this application");
        }

        systemLogsService.insert(ConstsEntryType.RESOURCE, source,
                ConstsAct.UPDATE, ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public void deleteResources(List<String> ids, UserInfo currentUser) {
        List<Resources> resources = new ArrayList<>();
        for (String id : ids) {
            Resources resource = resourcesService.get(id, currentUser.getInstId());
            if (resource == null) {
                throw new NotFoundException("RESOURCE_NOT_FOUND",
                        "Resource was not found: " + id);
            }
            resources.add(resource);
        }
        requireSaved(resourcesService.deleteBatch(ids, currentUser.getInstId()),
                "RESOURCE_DELETE_FAILED");
        systemLogsService.insert(ConstsEntryType.RESOURCE, ids,
                ConstsAct.DELETE, ConstsActResult.SUCCESS, currentUser);
    }

    public PermissionViews.TreeAttributesView resourceTree(
            PermissionViews.ResourceQuery query, UserInfo currentUser) {
        requireApp(query.appId(), currentUser);
        List<Resources> rows = resourcesService.query(
                Query.builder().eq("instid", currentUser.getInstId())
                        .eq("appid", query.appId()));
        List<PermissionViews.TreeNodeView> nodes = new ArrayList<>();
        for (Resources resource : rows) {
            PermissionViews.ResourceView view = dtoMapper.view(
                    resource, PermissionViews.ResourceView.class);
            nodes.add(new PermissionViews.TreeNodeView(
                    resource.getId(), null, resource.getResourceName(),
                    null, null, resource.getParentId(), null,
                    resource.getParentName(), false, true, view));
        }
        PermissionViews.TreeNodeView root = new PermissionViews.TreeNodeView(
                query.appId(), null, query.appName(), null, null,
                query.appId(), null, null, true, false, null);
        return new PermissionViews.TreeAttributesView(root, nodes, nodes.size());
    }

    public PageResult<PermissionViews.RoleMemberView> roleMembers(
            PermissionViews.RoleMemberQuery query, UserInfo currentUser) {
        RoleMember filter = roleMemberFilter(query, currentUser);
        return PageResult.from(roleMemberService.fetchPageResults(filter),
                source -> dtoMapper.view(source,
                        PermissionViews.RoleMemberView.class));
    }

    public PageResult<PermissionViews.RoleMemberView> membersInRole(
            PermissionViews.RoleMemberQuery query, UserInfo currentUser) {
        return roleMemberPage("memberInRole",
                roleMemberFilter(query, currentUser));
    }

    public PageResult<PermissionViews.RoleMemberView> membersNotInRole(
            PermissionViews.RoleMemberQuery query, UserInfo currentUser) {
        return roleMemberPage("memberNotInRole",
                roleMemberFilter(query, currentUser));
    }

    public PageResult<PermissionViews.RoleMemberView> membersPostNotInRole(
            PermissionViews.RoleMemberQuery query, UserInfo currentUser) {
        return roleMemberPage("memberPostNotInRole",
                roleMemberFilter(query, currentUser));
    }

    public PageResult<PermissionViews.RoleMemberView> groupsInRole(
            PermissionViews.RoleMemberQuery query, UserInfo currentUser) {
        return roleMemberPage("groupInRole", roleMemberFilter(query, currentUser));
    }

    public PageResult<PermissionViews.RoleMemberView> groupsNotInRole(
            PermissionViews.RoleMemberQuery query, UserInfo currentUser) {
        return roleMemberPage("groupNotInRole", roleMemberFilter(query, currentUser));
    }

    public long roleMemberCount(String roleId, UserInfo currentUser) {
        requireRole(roleId, currentUser);
        return roleMemberService.countMembers(roleId, currentUser.getInstId());
    }

    public PageResult<PermissionViews.RoleView> rolesWithoutMember(
            PermissionViews.RoleMemberQuery query, UserInfo currentUser) {
        RoleMember filter = roleMemberFilter(query, currentUser);
        return PageResult.from(roleMemberService.rolesNoMember(filter),
                source -> dtoMapper.view(source, PermissionViews.RoleView.class));
    }

    @Transactional
    public void addRoleMembers(PermissionViews.RoleMemberRequest request,
                               UserInfo currentUser) {
        if (StringUtils.isBlank(request.roleId())
                || StringUtils.isBlank(request.memberId())) {
            throw new ValidationException("ROLE_MEMBER_INPUT_REQUIRED",
                    "roleId and memberId are required");
        }
        List<String> memberIds = split(request.memberId());
        List<String> memberNames = split(request.memberName());
        if (memberIds.size() != memberNames.size()) {
            throw new ValidationException("ROLE_MEMBER_NAMES_MISMATCH",
                    "memberId and memberName must have the same number of values");
        }
        Roles role = requireRole(request.roleId(), currentUser);
        for (int index = 0; index < memberIds.size(); index++) {
            requireMember(memberIds.get(index), request.type(), currentUser);
            RoleMember member = new RoleMember(
                    request.roleId(),
                    request.roleName(),
                    memberIds.get(index),
                    memberNames.get(index),
                    request.type(),
                    currentUser.getId(),
                    currentUser.getInstId());
            member.setId(member.generateId());
            requireSaved(roleMemberService.insert(member),
                    "ROLE_MEMBER_CREATE_FAILED");
        }

    }

    @Transactional
    public void addMemberToRoles(PermissionViews.RoleMemberRequest request,
                                 UserInfo currentUser) {
        if (StringUtils.isBlank(request.username())
                || StringUtils.isBlank(request.roleId())) {
            throw new ValidationException("ROLE_MEMBER_INPUT_REQUIRED",
                    "username and roleId are required");
        }
        UserInfo user = userInfoService.findByUsernameAndInstId(request.username(),
                currentUser.getInstId());
        if (user == null) {
            throw new NotFoundException("USER_NOT_FOUND", "User was not found");
        }
        List<String> roleIds = split(request.roleId());
        List<String> roleNames = split(request.roleName());
        if (roleIds.size() != roleNames.size()) {
            throw new ValidationException("ROLE_NAMES_MISMATCH",
                    "roleId and roleName must have the same number of values");
        }
        for (int index = 0; index < roleIds.size(); index++) {
            Roles role = requireRole(roleIds.get(index), currentUser);
            RoleMember member = new RoleMember(
                    roleIds.get(index),
                    roleNames.get(index),
                    user.getId(),
                    user.getDisplayName(),
                    "USER",
                    currentUser.getId(),
                    currentUser.getInstId());
            member.setId(member.generateId());
            requireSaved(roleMemberService.insert(member),
                    "ROLE_MEMBER_CREATE_FAILED");

        }
    }

    @Transactional
    public void deleteRoleMembers(List<String> ids, UserInfo currentUser) {
        List<String> roleIds = new ArrayList<>();
        for (String id : ids) {
            RoleMember member = roleMemberService.get(id);
            if (member == null
                    || !currentUser.getInstId().equals(member.getInstId())) {
                throw new NotFoundException("ROLE_MEMBER_NOT_FOUND",
                        "Role member was not found: " + id);
            }
            requireSaved(roleMemberService.delete(id),
                    "ROLE_MEMBER_DELETE_FAILED");
            roleIds.add(member.getRoleId());
        }
        for (String roleId : roleIds.stream().distinct().toList()) {

        }
    }

    public PageResult<PermissionViews.RoleView> roles(
            PermissionViews.RoleQuery query, UserInfo currentUser) {
        Roles filter = roleFilter(query, currentUser);
        return PageResult.from(rolesService.fetchPageResults(filter),
                source -> dtoMapper.view(source, PermissionViews.RoleView.class));
    }

    public ApiEnvelope<Void> queryRoles(PermissionViews.RoleQuery query,
                                        UserInfo currentUser) {
        Roles filter = roleFilter(query, currentUser);
        return rolesService.query(filter).isEmpty()
                ? ApiEnvelope.failure("Role was not found")
                : ApiEnvelope.success();
    }

    public PermissionViews.RoleView role(String id, UserInfo currentUser) {
        Roles source = requireRole(id, currentUser);
        if (source == null) {
            throw new NotFoundException("ROLE_NOT_FOUND", "Role was not found");
        }
        return dtoMapper.view(source, PermissionViews.RoleView.class);
    }

    public PermissionViews.RoleChainView roleChain(String id, UserInfo currentUser) {
        Roles source = requireRole(id, currentUser);
        List<PermissionViews.RoleView> ancestors = new ArrayList<>();
        for (Roles ancestor : rolesService.inheritanceChain(source, currentUser.getInstId())) {
            if (!ancestor.getId().equals(source.getId())) {
                ancestors.add(dtoMapper.view(ancestor, PermissionViews.RoleView.class));
            }
        }
        return new PermissionViews.RoleChainView(
                dtoMapper.view(source, PermissionViews.RoleView.class), ancestors);
    }

    public List<PermissionViews.RoleView> effectiveRoles(String userId, UserInfo currentUser) {
        if (userInfoService.get(userId, currentUser.getInstId()) == null) {
            throw new NotFoundException("USER_NOT_FOUND", "User was not found: " + userId);
        }
        return rolesService.queryEffectiveRolesByUserId(userId, currentUser.getInstId())
                .stream()
                .map(source -> dtoMapper.view(source, PermissionViews.RoleView.class))
                .toList();
    }

    @Transactional
    public void createRole(PermissionViews.RoleView request, UserInfo currentUser) {
        Roles source = dtoMapper.entity(request, Roles.class);
        source.setId(source.generateId());
        if (StringUtils.isBlank(source.getRoleCode())) {
            source.setRoleCode(source.getId());
        }
        if (StringUtils.isBlank(source.getCategory())) {
            source.setCategory(Roles.Category.STATIC);
        }
        Roles parent = requireRoleParent(request.parentId(), source.getAppId(), currentUser);
        String codePath = parent == null
                ? RoleTree.rootPath(source.getId())
                : RoleTree.childPath(RoleTree.currentPath(parent), source.getId());
        requireRoleDepth(codePath);
        source.setParentId(parent == null ? null : parent.getId());
        source.setCodePath(codePath);
        source.setCreatedBy(currentUser.getId());
        source.setInstId(currentUser.getInstId());
        requireSaved(rolesService.insert(source), "ROLE_CREATE_FAILED");
        rolesService.refreshDynamicRoles(source);

        systemLogsService.insert(ConstsEntryType.ROLE, source,
                ConstsAct.CREATE, ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public void updateRole(PermissionViews.RoleView request, UserInfo currentUser) {
        Roles existing = requireRole(request.id(), currentUser);
        Roles source = dtoMapper.entity(request, Roles.class);
        if (StringUtils.isBlank(source.getCategory())) {
            source.setCategory(existing.getCategory());
        }
        if ("ROLE_ALL_USER".equalsIgnoreCase(source.getId())) {
            source.setDefaultAllUser();
        }
        String appId = source.getAppId() == null ? existing.getAppId() : source.getAppId();
        Roles parent = requireRoleParent(
                effectiveParentId(request, existing), appId, currentUser);
        if (parent != null && RoleTree.isSelfOrDescendant(parent, existing)) {
            throw new ValidationException("ROLE_PARENT_INVALID",
                    "A role cannot inherit from itself or its descendants: " + existing.getId());
        }
        String previousCodePath = RoleTree.currentPath(existing);
        String codePath = parent == null
                ? RoleTree.rootPath(existing.getId())
                : RoleTree.childPath(RoleTree.currentPath(parent), existing.getId());
        requireRoleDepth(codePath);
        requireSubtreeDepth(existing, previousCodePath, codePath, currentUser);
        source.setParentId(parent == null ? null : parent.getId());
        source.setCodePath(codePath);
        source.setModifiedBy(currentUser.getId());
        source.setInstId(currentUser.getInstId());
        requireSaved(rolesService.update(source), "ROLE_UPDATE_FAILED");
        requireSaved(rolesService.updateHierarchy(existing.getId(), currentUser.getInstId(),
                parent == null ? null : parent.getId(), codePath), "ROLE_UPDATE_FAILED");
        if (!previousCodePath.equals(codePath)) {
            rolesService.rebaseDescendantCodePaths(currentUser.getInstId(), previousCodePath,
                    codePath, existing.getId());
        }
        rolesService.refreshDynamicRoles(source);

        systemLogsService.insert(ConstsEntryType.ROLE, source,
                ConstsAct.UPDATE, ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public void deleteRoles(List<String> ids, UserInfo currentUser) {
        List<String> deletable = new ArrayList<>();
        List<Roles> deletableRoles = new ArrayList<>();
        for (String id : ids) {
            Roles role = requireRole(id, currentUser);
            if (isProtectedRole(role)) {
                continue;
            }
            deletable.add(id);
            deletableRoles.add(role);
        }
        for (String id : deletable) {
            requireSaved(rolesService.deleteById(id, currentUser.getInstId()),
                    "ROLE_DELETE_FAILED");
        }
        for (Roles role : deletableRoles) {

        }
        systemLogsService.insert(ConstsEntryType.ROLE, deletable,
                ConstsAct.DELETE, ConstsActResult.SUCCESS, currentUser);
    }

    private PageResult<PermissionViews.RoleMemberView> roleMemberPage(
            String mapperId, RoleMember filter) {
        return PageResult.from(
                roleMemberService.fetchPageResults(mapperId, filter),
                source -> dtoMapper.view(source,
                        PermissionViews.RoleMemberView.class));
    }

    private RoleMember roleMemberFilter(PermissionViews.RoleMemberQuery query,
                                        UserInfo currentUser) {
        RoleMember filter = dtoMapper.entity(query, RoleMember.class);
        filter.setInstId(currentUser.getInstId());
        return filter;
    }

    private Roles roleFilter(PermissionViews.RoleQuery query,
                             UserInfo currentUser) {
        Roles filter = dtoMapper.entity(query, Roles.class);
        filter.setInstId(currentUser.getInstId());
        return filter;
    }

    private Resources resourceFilter(PermissionViews.ResourceQuery query,
                                     UserInfo currentUser) {
        Resources filter = dtoMapper.entity(query, Resources.class);
        filter.setInstId(currentUser.getInstId());
        return filter;
    }

    private List<String> split(String values) {
        if (StringUtils.isBlank(values)) {
            return List.of();
        }
        return Arrays.stream(values.split(","))
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .toList();
    }

    private void requireAppAndGroup(String appId, String groupId,
                                    UserInfo currentUser) {
        if (StringUtils.isBlank(appId) || StringUtils.isBlank(groupId)) {
            throw new ValidationException("PERMISSION_INPUT_REQUIRED",
                    "appId and groupId are required");
        }
        requireApp(appId, currentUser);
        Groups group = groupsService.get(groupId, currentUser.getInstId());
        if (group == null) {
            throw new NotFoundException("GROUP_NOT_FOUND",
                    "Group was not found: " + groupId);
        }
    }

    private void requireApp(String appId, UserInfo currentUser) {
        Apps app = appsService.get(appId);
        if (app == null || !currentUser.getInstId().equals(app.getInstId())) {
            throw new NotFoundException("APPLICATION_NOT_FOUND",
                    "Application was not found: " + appId);
        }
    }

    private Roles requireRole(String roleId, UserInfo currentUser) {
        Roles role = rolesService.get(roleId, currentUser.getInstId());
        if (role == null) {
            throw new NotFoundException("ROLE_NOT_FOUND",
                    "Role was not found: " + roleId);
        }
        return role;
    }

    private Roles requireRoleParent(String parentId, String appId, UserInfo currentUser) {
        if (StringUtils.isBlank(parentId)) {
            return null;
        }
        Roles parent = rolesService.get(parentId, currentUser.getInstId());
        if (parent == null) {
            throw new ValidationException("ROLE_PARENT_NOT_FOUND",
                    "Parent role was not found: " + parentId);
        }
        // Keeping inheritance inside one application prevents a role from gaining another app's grants.
        if (!StringUtils.equals(parent.getAppId(), appId)) {
            throw new ValidationException("ROLE_PARENT_APP_MISMATCH",
                    "A role can only inherit from a role of the same application");
        }
        return parent;
    }

    private void requireRoleDepth(String codePath) {
        if (RoleTree.depth(codePath) > RoleTree.MAX_DEPTH) {
            throw new ValidationException("ROLE_DEPTH_EXCEEDED",
                    "Role inheritance depth must not exceed " + RoleTree.MAX_DEPTH);
        }
    }

    private void requireSubtreeDepth(Roles role, String previousCodePath, String codePath,
                                     UserInfo currentUser) {
        if (previousCodePath.equals(codePath)) {
            return;
        }
        int deepestDescendant = rolesService.maxSubtreeDepth(
                currentUser.getInstId(), previousCodePath, role.getId());
        if (deepestDescendant == 0) {
            return;
        }
        int descendantDepth = RoleTree.depth(codePath)
                + (deepestDescendant - RoleTree.depth(previousCodePath));
        if (descendantDepth > RoleTree.MAX_DEPTH) {
            throw new ValidationException("ROLE_DEPTH_EXCEEDED",
                    "Role inheritance depth must not exceed " + RoleTree.MAX_DEPTH);
        }
    }

    // A null parentId means the field was omitted; a blank value moves the role to the root.
    private static String effectiveParentId(PermissionViews.RoleView request, Roles existing) {
        return request.parentId() == null ? existing.getParentId() : request.parentId();
    }

    private void requireResourcesInApp(List<String> resourceIds, String appId,
                                       UserInfo currentUser) {
        for (String resourceId : resourceIds) {
            if (appId.equalsIgnoreCase(resourceId)) {
                continue;
            }
            Resources resource = resourcesService.get(
                    resourceId, currentUser.getInstId());
            if (resource == null || !appId.equalsIgnoreCase(resource.getAppId())) {
                throw new NotFoundException("RESOURCE_NOT_FOUND",
                        "Resource was not found in application: " + resourceId);
            }
        }
    }

    private void requireMember(String memberId, String type, UserInfo currentUser) {
        if (RoleMemberType.isUser(type) && userInfoService.get(
                memberId, currentUser.getInstId()) == null) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + memberId);
        }
        if (RoleMemberType.isGroup(type) && groupsService.get(
                memberId, currentUser.getInstId()) == null) {
            throw new NotFoundException("GROUP_NOT_FOUND",
                    "Group was not found: " + memberId);
        }
    }

    private boolean isProtectedRole(Roles role) {
        return PROTECTED_ROLE_IDS.stream().anyMatch(value ->
                value.equalsIgnoreCase(role.getId())
                        || value.equalsIgnoreCase(role.getRoleCode()));
    }

    private void requireSaved(boolean saved, String code) {
        if (!saved) {
            throw new ConflictException(code,
                    "The requested permission change could not be saved");
        }
    }

    private void requireValidPermission(Resources source, UserInfo currentUser) {
        String permission = source.getPermission();
        if (permission == null || !PERMISSION_PATTERN.matcher(permission).matches()
                || permission.contains("*")) {
            throw new ValidationException("RESOURCE_PERMISSION_INVALID",
                    "permission must match ^[a-z][a-z0-9_.:-]{1,199}$ and must not contain '*'");
        }
        List<Resources> duplicates = resourcesService.query(
                Query.builder()
                        .eq("instid", currentUser.getInstId())
                        .eq("appid", source.getAppId())
                        .eq("permission", permission)
                        .eq("status", "1"));
        boolean conflict = duplicates.stream().anyMatch(resource ->
                !resource.getId().equals(source.getId()));
        if (conflict) {
            throw new ConflictException("RESOURCE_PERMISSION_CONFLICT",
                    "The resource permission already exists in this application");
        }
    }
}
