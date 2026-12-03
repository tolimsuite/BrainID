package cn.tolim.brainid.mgpt.application.manifest;

import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import cn.tolim.brainid.communal.data.permissions.entity.Resources;
import cn.tolim.brainid.communal.data.permissions.service.ResourcesService;
import cn.tolim.brainid.mgpt.permission.PermissionApplicationService;
import cn.tolim.brainid.platform.sdk.manifest.model.BrainIdManifest;
import cn.tolim.brainid.platform.sdk.manifest.model.ManifestApiPermission;
import cn.tolim.brainid.platform.sdk.manifest.model.ManifestDataPermission;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApplicationManifestImporterTest {

    private final PermissionApplicationService permissionService =
            mock(PermissionApplicationService.class);
    private final ResourcesService resourcesService = mock(ResourcesService.class);
    private final AuthorizationVersionService versionService =
            mock(AuthorizationVersionService.class);
    private final ApplicationManifestImporter importer =
            new ApplicationManifestImporter(
                    permissionService, resourcesService, versionService);

    @Test
    void importsApiAndDataPermissionCatalog() {
        Resources apiResource = new Resources();
        apiResource.setId("resource-1");
        Resources dataResource = new Resources();
        dataResource.setId("resource-2");
        when(resourcesService.query(any(Query.class)))
                .thenReturn(
                        List.of(),
                        List.of(apiResource),
                        List.of(),
                        List.of(dataResource));

        BrainIdManifest manifest = new BrainIdManifest(
                "app-1",
                "Application",
                "1",
                List.of(new ManifestApiPermission(
                        "api:order:read", "Read", "GET", "/api/orders", null)),
                List.of(),
                List.of(),
                List.of(new ManifestDataPermission(
                        "dataset:order",
                        "Order dataset",
                        "order",
                        List.of("read", "export"),
                        List.of("owner_id", "department_id"))));
        ApplicationManifestSyncResult result = importer.importManifest(
                app(), manifest, actor(), "http://app/.well-known/brainid-manifest");

        assertThat(result.apiPermissions()).isEqualTo(1);
        assertThat(result.dataPermissions()).isEqualTo(1);
        verify(permissionService, times(2)).createResource(any(), any());
        verify(versionService).bumpApp("inst-1", "app-1");
    }

    private static Apps app() {
        Apps app = new Apps();
        app.setId("app-1");
        app.setAppName("Application");
        app.setInstId("inst-1");
        return app;
    }

    private static UserInfo actor() {
        UserInfo user = new UserInfo();
        user.setId("admin-1");
        user.setUsername("admin");
        user.setInstId("inst-1");
        user.setStatus(1);
        return user;
    }
}
