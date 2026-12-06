package cn.tolim.brainid.communal.data.scope;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ScopePermissionServiceTest {

    private final ScopePermissionRepository repository = mock(ScopePermissionRepository.class);
    private final ScopePermissionService service = new ScopePermissionService(repository);

    @Test
    void emptyScopesResolveToNoPermissions() {
        assertThat(service.permissions("inst-1", "app-1", Set.of())).isEmpty();
        verifyNoInteractions(repository);
    }

    @Test
    void permissionsAreResolvedForTheRequestedTenantAndScopes() {
        when(repository.findByAppAndScopes("inst-1", "app-1", Set.of("orders", "profile")))
                .thenReturn(List.of(
                        mapping("orders.read"),
                        mapping("orders.write"),
                        mapping("orders.read")));

        Set<String> permissions = service.permissions("inst-1", "app-1",
                Set.of("orders", "profile"));

        assertThat(permissions).containsExactly("orders.read", "orders.write");
    }

    @Test
    void anotherTenantDoesNotResolveItsMappings() {
        when(repository.findByAppAndScopes("inst-2", "app-1", Set.of("orders")))
                .thenReturn(List.of());

        Set<String> permissions = service.permissions("inst-2", "app-1", Set.of("orders"));

        assertThat(permissions).isEmpty();
    }

    @Test
    void unmappedScopesResolveToNoPermissions() {
        when(repository.findByAppAndScopes("inst-1", "app-1", Set.of("profile")))
                .thenReturn(List.of());

        assertThat(service.permissions("inst-1", "app-1", Set.of("profile"))).isEmpty();
    }

    private static ScopePermission mapping(String permissionCode) {
        return new ScopePermission("id-" + permissionCode, "inst-1", "app-1", "orders",
                "resource-1", permissionCode, "admin-1", Instant.now());
    }
}