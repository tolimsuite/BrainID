package cn.tolim.brainid.mgpt.application.manifest;

import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import cn.tolim.brainid.communal.data.permissions.entity.Resources;
import cn.tolim.brainid.communal.data.permissions.service.ResourcesService;
import cn.tolim.brainid.mgpt.permission.PermissionApplicationService;
import cn.tolim.brainid.mgpt.permission.PermissionViews;
import cn.tolim.brainid.platform.sdk.manifest.model.BrainIdManifest;
import cn.tolim.brainid.platform.sdk.manifest.model.ManifestApiPermission;
import cn.tolim.brainid.platform.sdk.manifest.model.ManifestButtonPermission;
import cn.tolim.brainid.platform.sdk.manifest.model.ManifestDataPermission;
import cn.tolim.brainid.platform.sdk.manifest.model.ManifestMenuPermission;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ApplicationManifestImporter {

    private final PermissionApplicationService permissionService;
    private final ResourcesService resourcesService;
    private final AuthorizationVersionService versionService;

    public ApplicationManifestImporter(
            PermissionApplicationService permissionService,
            ResourcesService resourcesService,
            AuthorizationVersionService versionService) {
        this.permissionService = permissionService;
        this.resourcesService = resourcesService;
        this.versionService = versionService;
    }

    @Transactional
    public ApplicationManifestSyncResult importManifest(
            Apps app, BrainIdManifest manifest, UserInfo actor, String manifestUrl) {
        Map<String, String> resourceIds = new LinkedHashMap<>();
        for (ManifestApiPermission api : manifest.apiPermissions()) {
            resourceIds.put(api.code(), syncResource(
                    app, actor, api.code(), api.name(), "API",
                    api.path(), api.method(), api.description(), null));
        }
        for (ManifestMenuPermission menu : manifest.menuPermissions()) {
            resourceIds.put(menu.code(), syncResource(
                    app, actor, menu.code(), menu.name(), "MENU",
                    menu.path(), null, null, null));
        }
        for (ManifestButtonPermission button : manifest.buttonPermissions()) {
            resourceIds.put(button.code(), syncResource(
                    app, actor, button.code(), button.name(), "BUTTON",
                    null, null, null, null));
        }
        for (ManifestDataPermission data : manifest.dataPermissions()) {
            resourceIds.put(data.code(), syncResource(
                    app, actor, data.code(), data.name(), "DATASET",
                    null, null, null, null));
        }
        applyParents(app, actor, manifest, resourceIds);
        versionService.bumpApp(app.getInstId(), app.getId());
        return new ApplicationManifestSyncResult(
                app.getId(),
                manifest.version(),
                manifestUrl,
                manifest.apiPermissions().size(),
                manifest.menuPermissions().size(),
                manifest.buttonPermissions().size(),
                manifest.dataPermissions().size());
    }

    private void applyParents(
            Apps app,
            UserInfo actor,
            BrainIdManifest manifest,
            Map<String, String> resourceIds) {
        Map<String, String> menuNames = new HashMap<>();
        for (ManifestMenuPermission menu : manifest.menuPermissions()) {
            menuNames.put(menu.code(), menu.name());
        }
        for (ManifestMenuPermission menu : manifest.menuPermissions()) {
            if (menu.parent() != null) {
                updateParent(
                        app, actor, resourceIds.get(menu.code()), menu.code(),
                        menu.name(), "MENU", menu.path(), menu.parent(),
                        menuNames.get(menu.parent()), resourceIds);
            }
        }
        for (ManifestButtonPermission button : manifest.buttonPermissions()) {
            if (button.parent() != null) {
                updateParent(
                        app, actor, resourceIds.get(button.code()), button.code(),
                        button.name(), "BUTTON", null, button.parent(),
                        menuNames.get(button.parent()), resourceIds);
            }
        }
    }

    private void updateParent(
            Apps app,
            UserInfo actor,
            String id,
            String code,
            String name,
            String type,
            String path,
            String parentCode,
            String parentName,
            Map<String, String> resourceIds) {
        String parentId = resourceIds.get(parentCode);
        if (parentId == null) {
            throw new IllegalStateException(
                    "Manifest parent was not imported: " + parentCode);
        }
        PermissionViews.ResourceView existing = permissionService.resource(id, actor);
        permissionService.updateResource(
                new PermissionViews.ResourceView(
                        id,
                        name,
                        type,
                        existing.resourceIcon(),
                        existing.resourceStyle(),
                        path,
                        null,
                        code,
                        app.getId(),
                        app.getAppName(),
                        parentId,
                        parentName,
                        "1",
                        existing.description(),
                        existing.createdBy(),
                        existing.createdDate(),
                        existing.modifiedBy(),
                        existing.modifiedDate(),
                        actor.getInstId(),
                        existing.instName()),
                actor);
    }

    private String syncResource(
            Apps app,
            UserInfo actor,
            String code,
            String name,
            String type,
            String path,
            String action,
            String description,
            String parentId) {
        List<Resources> existing = resourcesService.query(Query.builder()
                .eq("instid", app.getInstId())
                .eq("appid", app.getId())
                .eq("permission", code)
                .eq("status", "1"));
        if (existing.isEmpty()) {
            permissionService.createResource(
                    resourceView(
                            null, app, actor, code, name, type,
                            path, action, description, parentId),
                    actor);
            existing = resourcesService.query(Query.builder()
                    .eq("instid", app.getInstId())
                    .eq("appid", app.getId())
                    .eq("permission", code)
                    .eq("status", "1"));
            if (existing.isEmpty()) {
                throw new IllegalStateException(
                        "Manifest resource was not persisted: " + code);
            }
            return existing.getFirst().getId();
        }
        String id = existing.getFirst().getId();
        permissionService.updateResource(
                resourceView(
                        id, app, actor, code, name, type,
                        path, action, description, parentId),
                actor);
        return id;
    }

    private PermissionViews.ResourceView resourceView(
            String id,
            Apps app,
            UserInfo actor,
            String code,
            String name,
            String type,
            String path,
            String action,
            String description,
            String parentId) {
        return new PermissionViews.ResourceView(
                id,
                name,
                type,
                null,
                null,
                path,
                action,
                code,
                app.getId(),
                app.getAppName(),
                parentId,
                null,
                "1",
                description,
                actor.getId(),
                null,
                null,
                null,
                actor.getInstId(),
                null);
    }
}
