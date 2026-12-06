package cn.tolim.brainid.mgpt.authorization;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.permissions.entity.Resources;
import cn.tolim.brainid.communal.data.permissions.service.ResourcesService;
import cn.tolim.brainid.communal.data.scope.ScopePermission;
import cn.tolim.brainid.communal.data.scope.ScopePermissionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class ScopePermissionApplicationService {

    private final ScopePermissionRepository scopePermissionRepository;
    private final AppsService appsService;
    private final ResourcesService resourcesService;
    private final ConsoleScopeGuard scopeGuard;

    public ScopePermissionApplicationService(ScopePermissionRepository scopePermissionRepository,
                                             AppsService appsService,
                                             ResourcesService resourcesService,
                                             ConsoleScopeGuard scopeGuard) {
        this.scopePermissionRepository = scopePermissionRepository;
        this.appsService = appsService;
        this.resourcesService = resourcesService;
        this.scopeGuard = scopeGuard;
    }

    @Transactional(readOnly = true)
    public AuthorizationPage<ScopePermissionViews.ScopePermissionView> mappings(
            String appId, String scope, int page, int size, UserInfo currentUser) {
        String instId = currentUser.getInstId();
        if (appId == null || appId.isBlank()) {
            if (!scopeGuard.isInstanceAdmin(currentUser)) {
                throw new ValidationException("SCOPE_PERMISSION_APP_REQUIRED",
                        "An application is required to list its OAuth scope mappings");
            }
        } else {
            requireApplication(appId, currentUser);
        }
        return page(instId, appId, blankToNull(scope), page, size);
    }

    @Transactional
    public ScopePermissionViews.ScopePermissionView create(
            ScopePermissionViews.ScopePermissionCreateRequest request, UserInfo currentUser) {
        String instId = currentUser.getInstId();
        requireApplication(request.appId(), currentUser);
        requireResource(request.appId(), request.resourceId(), instId);
        return view(scopePermissionRepository.insert(instId, request.appId(), request.scope(),
                request.resourceId(), request.permissionCode(), currentUser.getId()));
    }

    @Transactional
    public void delete(String id, UserInfo currentUser) {
        ScopePermission mapping = requireMapping(id, currentUser);
        requireApplication(mapping.appId(), currentUser);
        if (!scopePermissionRepository.delete(currentUser.getInstId(), id)) {
            throw new NotFoundException("SCOPE_PERMISSION_NOT_FOUND",
                    "Scope mapping was not found: " + id);
        }
    }

    @Transactional
    public AuthorizationPage<ScopePermissionViews.ScopePermissionView> replace(
            ScopePermissionViews.ScopeMappingReplaceRequest request, int page, int size,
            UserInfo currentUser) {
        String instId = currentUser.getInstId();
        requireApplication(request.appId(), currentUser);
        requireUniqueEntries(request.mappings());
        for (ScopePermissionViews.ScopeMappingEntry entry : request.mappings()) {
            requireResource(request.appId(), entry.resourceId(), instId);
        }
        scopePermissionRepository.deleteByAppAndScope(instId, request.appId(), request.scope());
        for (ScopePermissionViews.ScopeMappingEntry entry : request.mappings()) {
            scopePermissionRepository.insert(instId, request.appId(), request.scope(),
                    entry.resourceId(), entry.permissionCode(), currentUser.getId());
        }
        return page(instId, request.appId(), request.scope(), page, size);
    }

    private AuthorizationPage<ScopePermissionViews.ScopePermissionView> page(
            String instId, String appId, String scope, int page, int size) {
        long total = scopePermissionRepository.count(instId, appId, scope);
        List<ScopePermissionViews.ScopePermissionView> rows = scopePermissionRepository
                .list(instId, appId, scope, AuthorizationPage.pageSize(size),
                        AuthorizationPage.offset(page, size))
                .stream()
                .map(ScopePermissionApplicationService::view)
                .toList();
        return new AuthorizationPage<>(AuthorizationPage.pageNumber(page),
                AuthorizationPage.pageSize(size), total, rows);
    }

    private ScopePermission requireMapping(String id, UserInfo currentUser) {
        ScopePermission mapping = scopePermissionRepository.findById(currentUser.getInstId(), id);
        if (mapping == null) {
            throw new NotFoundException("SCOPE_PERMISSION_NOT_FOUND",
                    "Scope mapping was not found: " + id);
        }
        return mapping;
    }

    private Apps requireApplication(String appId, UserInfo currentUser) {
        Apps application = appsService.get(appId);
        if (application == null
                || !currentUser.getInstId().equals(application.getInstId())) {
            throw new NotFoundException("APPLICATION_NOT_FOUND",
                    "Application was not found: " + appId);
        }
        scopeGuard.requireApplicationScope(currentUser, application);
        return application;
    }

    private Resources requireResource(String appId, String resourceId, String instId) {
        Resources resource = resourcesService.get(resourceId, instId);
        if (resource == null || !appId.equalsIgnoreCase(resource.getAppId())) {
            throw new NotFoundException("RESOURCE_NOT_FOUND",
                    "Resource was not found in application: " + resourceId);
        }
        return resource;
    }

    // The unique constraint covers the mapping target, so request duplicates must fail before insert.
    private static void requireUniqueEntries(List<ScopePermissionViews.ScopeMappingEntry> entries) {
        Set<String> targets = new HashSet<>();
        for (ScopePermissionViews.ScopeMappingEntry entry : entries) {
            String target = entry.resourceId() + "->" + entry.permissionCode();
            if (!targets.add(target)) {
                throw new ValidationException("SCOPE_PERMISSION_DUPLICATE",
                        "Duplicate scope mapping entry: " + target);
            }
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static ScopePermissionViews.ScopePermissionView view(ScopePermission mapping) {
        return new ScopePermissionViews.ScopePermissionView(mapping.id(), mapping.appId(),
                mapping.scope(), mapping.resourceId(), mapping.permissionCode(),
                mapping.createdBy(), mapping.createdDate());
    }
}