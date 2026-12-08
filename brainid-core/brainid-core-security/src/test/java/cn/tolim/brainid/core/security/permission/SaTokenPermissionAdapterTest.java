package cn.tolim.brainid.core.security.permission;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class SaTokenPermissionAdapterTest {

    private final RecordingRolePermissionSource source = new RecordingRolePermissionSource();
    private final SaTokenPermissionAdapter adapter = new SaTokenPermissionAdapter(source);

    @Test
    void resolvesPermissionsWithStringLoginId() {
        source.permissions = List.of("user:read");

        List<String> permissions = adapter.getPermissionList("user-1", "login");

        assertThat(permissions).isSameAs(source.permissions);
        assertThat(source.requestedLoginId).isEqualTo("user-1");
    }

    @Test
    void resolvesRolesWithStringLoginId() {
        source.roles = List.of("admin");

        List<String> roles = adapter.getRoleList("user-1", "login");

        assertThat(roles).isSameAs(source.roles);
        assertThat(source.requestedLoginId).isEqualTo("user-1");
    }

    @Test
    void convertsNonStringLoginIdWithStringValueOf() {
        source.permissions = List.of("user:read");
        source.roles = List.of("admin");

        assertThat(adapter.getPermissionList(42L, "login")).containsExactly("user:read");
        assertThat(source.requestedLoginId).isEqualTo("42");
        assertThat(adapter.getRoleList(42L, "login")).containsExactly("admin");
        assertThat(source.requestedLoginId).isEqualTo("42");
    }

    @Test
    void ignoresLoginType() {
        source.permissions = List.of("user:read");
        source.roles = List.of("admin");

        assertThat(adapter.getPermissionList("user-1", "client")).containsExactly("user:read");
        assertThat(adapter.getRoleList("user-1", "client")).containsExactly("admin");
    }

    private static final class RecordingRolePermissionSource implements RolePermissionSource {

        private List<String> permissions = List.of();
        private List<String> roles = List.of();
        private String requestedLoginId;

        @Override
        public List<String> permissions(String loginId) {
            requestedLoginId = loginId;
            return permissions;
        }

        @Override
        public List<String> roles(String loginId) {
            requestedLoginId = loginId;
            return roles;
        }
    }
}