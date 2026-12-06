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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ScopePermissionApplicationServiceTest {

    private static final String INST_ID = "inst-1";
    private static final String APP_ID = "app-1";

    private final ScopePermissionRepository scopePermissionRepository =
            mock(ScopePermissionRepository.class);
    private final AppsService appsService = mock(AppsService.class);
    private final ResourcesService resourcesService = mock(ResourcesService.class);
    private final ConsoleScopeGuard scopeGuard = mock(ConsoleScopeGuard.class);
    private final ScopePermissionApplicationService service =
            new ScopePermissionApplicationService(scopePermissionRepository, appsService,
                    resourcesService, scopeGuard);
    private final UserInfo currentUser = currentUser();
    private Apps application;

    @BeforeEach
    void setUp() {
        application = new Apps();
        application.setId(APP_ID);
        application.setInstId(INST_ID);
        when(appsService.get(APP_ID)).thenReturn(application);
    }

    @Test
    void listRequiresAnApplicationForNonInstanceAdministrators() {
        assertThatThrownBy(() -> service.mappings(null, null, 1, 20, currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("application");
        verifyNoInteractions(scopePermissionRepository);
    }

    @Test
    void listReturnsMappingsOfTheCurrentTenant() {
        when(scopePermissionRepository.count(INST_ID, APP_ID, "orders")).thenReturn(1L);
        when(scopePermissionRepository.list(INST_ID, APP_ID, "orders", 20, 0))
                .thenReturn(List.of(mapping("mapping-1", "orders.read")));

        AuthorizationPage<ScopePermissionViews.ScopePermissionView> page =
                service.mappings(APP_ID, " orders ", 1, 20, currentUser);

        verify(scopeGuard).requireApplicationScope(currentUser, application);
        assertThat(page.total()).isEqualTo(1);
        assertThat(page.rows()).extracting(ScopePermissionViews.ScopePermissionView::permissionCode)
                .containsExactly("orders.read");
    }

    @Test
    void createStoresAMappingForAResourceOfTheApplication() {
        when(resourcesService.get("resource-1", INST_ID)).thenReturn(resource(APP_ID));
        when(scopePermissionRepository.insert(INST_ID, APP_ID, "orders", "resource-1",
                "orders.read", "admin-1")).thenReturn(mapping("mapping-1", "orders.read"));

        ScopePermissionViews.ScopePermissionView created = service.create(
                new ScopePermissionViews.ScopePermissionCreateRequest(APP_ID, "orders",
                        "resource-1", "orders.read"), currentUser);

        assertThat(created.id()).isEqualTo("mapping-1");
        assertThat(created.appId()).isEqualTo(APP_ID);
        assertThat(created.permissionCode()).isEqualTo("orders.read");
    }

    @Test
    void createRejectsAResourceOutsideTheApplication() {
        Resources foreign = resource("app-2");
        when(resourcesService.get("resource-2", INST_ID)).thenReturn(foreign);

        assertThatThrownBy(() -> service.create(
                new ScopePermissionViews.ScopePermissionCreateRequest(APP_ID, "orders",
                        "resource-2", "orders.read"), currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("resource-2");
        verify(scopePermissionRepository, never()).insert(anyString(), anyString(), anyString(),
                anyString(), anyString(), anyString());
    }

    @Test
    void createRejectsAnUnknownApplication() {
        when(appsService.get("missing-app")).thenReturn(null);

        assertThatThrownBy(() -> service.create(
                new ScopePermissionViews.ScopePermissionCreateRequest("missing-app", "orders",
                        "resource-1", "orders.read"), currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("missing-app");
    }

    @Test
    void deleteRejectsAMappingOutsideTheCurrentTenant() {
        when(scopePermissionRepository.findById(INST_ID, "mapping-1")).thenReturn(null);

        assertThatThrownBy(() -> service.delete("mapping-1", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("mapping-1");
        verify(scopePermissionRepository, never()).delete(anyString(), anyString());
    }

    @Test
    void deleteRemovesTheMapping() {
        when(scopePermissionRepository.findById(INST_ID, "mapping-1"))
                .thenReturn(mapping("mapping-1", "orders.read"));
        when(scopePermissionRepository.delete(INST_ID, "mapping-1")).thenReturn(true);

        service.delete("mapping-1", currentUser);

        verify(scopeGuard).requireApplicationScope(currentUser, application);
        verify(scopePermissionRepository).delete(INST_ID, "mapping-1");
    }

    @Test
    void replaceRejectsDuplicateEntries() {
        ScopePermissionViews.ScopeMappingEntry entry =
                new ScopePermissionViews.ScopeMappingEntry("resource-1", "orders.read");

        assertThatThrownBy(() -> service.replace(
                new ScopePermissionViews.ScopeMappingReplaceRequest(APP_ID, "orders",
                        List.of(entry, entry)), 1, 20, currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Duplicate");
        verify(scopePermissionRepository, never()).deleteByAppAndScope(anyString(), anyString(),
                anyString());
    }

    @Test
    void replaceDeletesAndInsertsTheRequestedMappings() {
        when(resourcesService.get("resource-1", INST_ID)).thenReturn(resource(APP_ID));
        when(scopePermissionRepository.count(INST_ID, APP_ID, "orders")).thenReturn(1L);
        when(scopePermissionRepository.list(INST_ID, APP_ID, "orders", 20, 0))
                .thenReturn(List.of(mapping("mapping-1", "orders.read")));

        AuthorizationPage<ScopePermissionViews.ScopePermissionView> page = service.replace(
                new ScopePermissionViews.ScopeMappingReplaceRequest(APP_ID, "orders",
                        List.of(new ScopePermissionViews.ScopeMappingEntry("resource-1",
                                "orders.read"))), 1, 20, currentUser);

        InOrder order = inOrder(scopePermissionRepository);
        order.verify(scopePermissionRepository).deleteByAppAndScope(INST_ID, APP_ID, "orders");
        order.verify(scopePermissionRepository).insert(INST_ID, APP_ID, "orders", "resource-1",
                "orders.read", "admin-1");
        assertThat(page.rows()).hasSize(1);
    }

    @Test
    void replaceWithAnEmptyListClearsTheScopeMappings() {
        when(scopePermissionRepository.list(INST_ID, APP_ID, "orders", 20, 0))
                .thenReturn(List.of());

        AuthorizationPage<ScopePermissionViews.ScopePermissionView> page = service.replace(
                new ScopePermissionViews.ScopeMappingReplaceRequest(APP_ID, "orders", List.of()),
                1, 20, currentUser);

        verify(scopePermissionRepository).deleteByAppAndScope(INST_ID, APP_ID, "orders");
        verify(scopePermissionRepository, never()).insert(anyString(), anyString(), anyString(),
                anyString(), anyString(), anyString());
        assertThat(page.rows()).isEmpty();
    }

    private static UserInfo currentUser() {
        UserInfo user = new UserInfo();
        user.setId("admin-1");
        user.setUsername("admin");
        user.setInstId(INST_ID);
        return user;
    }

    private static Resources resource(String appId) {
        Resources resource = new Resources();
        resource.setId("resource-1");
        resource.setAppId(appId);
        resource.setPermission("orders.read");
        return resource;
    }

    private static ScopePermission mapping(String id, String permissionCode) {
        return new ScopePermission(id, INST_ID, APP_ID, "orders", "resource-1",
                permissionCode, "admin-1", Instant.now());
    }
}