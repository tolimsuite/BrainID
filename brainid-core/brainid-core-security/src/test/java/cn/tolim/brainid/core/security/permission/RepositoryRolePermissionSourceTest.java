package cn.tolim.brainid.core.security.permission;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import cn.tolim.brainid.core.security.repository.RolePermissionRepository;
import cn.tolim.brainid.core.security.role.Permission;
import cn.tolim.brainid.core.security.role.Role;
import cn.tolim.brainid.core.security.role.RoleStatus;
import org.junit.jupiter.api.Test;

class RepositoryRolePermissionSourceTest {

    private final RecordingRolePermissionRepository repository = new RecordingRolePermissionRepository();
    private final RepositoryRolePermissionSource source = new RepositoryRolePermissionSource(repository);

    @Test
    void resolvesPermissionCodesForNumericLoginId() {
        repository.permissions.put(42L, List.of(
                permission("user:read"),
                permission("user:write")));

        assertThat(source.permissions("42")).containsExactly("user:read", "user:write");
        assertThat(repository.queriedAccountIds).containsExactly(42L);
    }

    @Test
    void resolvesRoleCodesForNumericLoginId() {
        repository.roles.put(42L, List.of(role("admin"), role("operator")));

        assertThat(source.roles("42")).containsExactly("admin", "operator");
        assertThat(repository.queriedAccountIds).containsExactly(42L);
    }

    @Test
    void deniesNonNumericLoginIdWithoutQuerying() {
        assertThat(source.permissions("user-1")).isEmpty();
        assertThat(source.roles("user-1")).isEmpty();
        assertThat(repository.queriedAccountIds).isEmpty();
    }

    @Test
    void deniesBlankLoginIdWithoutQuerying() {
        assertThat(source.permissions("")).isEmpty();
        assertThat(source.roles("")).isEmpty();
        assertThat(source.permissions(" ")).isEmpty();
        assertThat(source.roles(" ")).isEmpty();
        assertThat(source.permissions(null)).isEmpty();
        assertThat(source.roles(null)).isEmpty();
        assertThat(repository.queriedAccountIds).isEmpty();
    }

    @Test
    void deniesNumericLoginIdOutsideLongRangeWithoutQuerying() {
        assertThat(source.permissions("99999999999999999999")).isEmpty();
        assertThat(source.roles("99999999999999999999")).isEmpty();
        assertThat(repository.queriedAccountIds).isEmpty();
    }

    @Test
    void resolvesEmptyListsForAccountWithoutGrants() {
        assertThat(source.permissions("7")).isEmpty();
        assertThat(source.roles("7")).isEmpty();
        assertThat(repository.queriedAccountIds).containsExactly(7L, 7L);
    }

    private static Permission permission(String code) {
        return new Permission(1L, code, code, "user", "read", 0, Instant.EPOCH, Instant.EPOCH);
    }

    private static Role role(String code) {
        return new Role(1L, code, code, RoleStatus.ACTIVE, 0, Instant.EPOCH, Instant.EPOCH);
    }

    private static final class RecordingRolePermissionRepository implements RolePermissionRepository {

        private final Map<Long, List<Permission>> permissions = new HashMap<>();
        private final Map<Long, List<Role>> roles = new HashMap<>();
        private final List<Long> queriedAccountIds = new ArrayList<>();

        @Override
        public List<Permission> findPermissionsByAccountId(long accountId) {
            queriedAccountIds.add(accountId);
            return permissions.getOrDefault(accountId, List.of());
        }

        @Override
        public List<Role> findRolesByAccountId(long accountId) {
            queriedAccountIds.add(accountId);
            return roles.getOrDefault(accountId, List.of());
        }

        @Override
        public List<Role> listRoles() {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<Role> findRoleByCode(String code) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Role createRole(String code, String name) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Permission createPermission(String code, String name, String resource, String action) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void assignRoleToAccount(long accountId, long roleId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void grantPermissionToRole(long roleId, long permissionId) {
            throw new UnsupportedOperationException();
        }
    }
}