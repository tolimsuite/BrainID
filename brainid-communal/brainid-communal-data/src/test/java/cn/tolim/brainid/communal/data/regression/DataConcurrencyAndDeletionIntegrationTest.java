package cn.tolim.brainid.communal.data.regression;

import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.permissions.entity.Permission;
import cn.tolim.brainid.communal.data.permissions.entity.PermissionRole;
import cn.tolim.brainid.communal.data.permissions.entity.Resources;
import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.permissions.service.PermissionRoleService;
import cn.tolim.brainid.communal.data.permissions.service.PermissionService;
import cn.tolim.brainid.communal.data.permissions.service.ResourcesService;
import cn.tolim.brainid.communal.data.permissions.service.RolesService;
import cn.tolim.brainid.communal.data.support.AbstractPostgresDataIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

class DataConcurrencyAndDeletionIntegrationTest extends AbstractPostgresDataIntegrationTest {

    private static final String INST_A = "inst-concurrency-a";
    private static final String INST_B = "inst-concurrency-b";

    @Autowired
    private PermissionService permissionService;

    @Autowired
    private PermissionRoleService permissionRoleService;

    @Autowired
    private RolesService rolesService;

    @Autowired
    private GroupsService groupsService;

    @Autowired
    private ResourcesService resourcesService;

    @Test
    void permitsOnlyOneConcurrentActivePermissionForSubject() throws Exception {
        List<Boolean> results = runConcurrently(
                () -> insertPermission("permission-concurrent-1"),
                () -> insertPermission("permission-concurrent-2"));

        assertThat(results).containsExactlyInAnyOrder(true, false);
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from brainid_permission
                where instid = ? and appid = 'app-concurrent'
                  and groupid = 'group-concurrent' and resourceid = 'resource-concurrent'
                  and status = 1
                """, Integer.class, INST_A)).isEqualTo(1);
    }

    @Test
    void permitsOnlyOneConcurrentGroupMembership() throws Exception {
        jdbcTemplate.update("""
                insert into brainid_groups (id, groupname, status, instid)
                values ('group-concurrent', 'Concurrent', 1, ?)
                """, INST_A);
        jdbcTemplate.update("""
                insert into brainid_userinfo
                    (id, username, password, decipherable, status, sortindex, instid)
                values ('user-concurrent', 'user-concurrent', 'password', 'password', 1, 1, ?)
                """, INST_A);

        List<Boolean> results = runConcurrently(
                () -> insertGroupMember("member-concurrent-1"),
                () -> insertGroupMember("member-concurrent-2"));

        assertThat(results).containsExactlyInAnyOrder(true, false);
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from brainid_group_member
                where groupid = 'group-concurrent' and memberid = 'user-concurrent'
                  and type = 'USER'
                """, Integer.class)).isEqualTo(1);
    }

    @Test
    void reportsMissingPermissionRowsAsFailedDeletes() {
        insertPermission("permission-existing");
        Permission existing = new Permission();
        existing.setId("permission-existing");
        existing.setInstId(INST_A);
        Permission missing = new Permission();
        missing.setId("permission-missing");
        missing.setInstId(INST_A);

        assertThat(permissionService.deleteGroupPrivileges(List.of(existing))).isTrue();
        assertThat(jdbcTemplate.queryForObject("""
                select status from brainid_permission where id = 'permission-existing'
                """, Integer.class)).isEqualTo(9);
        assertThat(permissionService.deleteGroupPrivileges(List.of(missing))).isFalse();

        jdbcTemplate.update("""
                insert into brainid_permission_role
                    (id, appid, roleid, resourceid, status, instid)
                values ('permission-role-existing', 'app-concurrent', 'role-concurrent',
                        'resource-concurrent', 1, ?)
                """, INST_A);
        PermissionRole existingRole = new PermissionRole();
        existingRole.setId("permission-role-existing");
        existingRole.setInstId(INST_A);
        PermissionRole missingRole = new PermissionRole();
        missingRole.setId("permission-role-missing");
        missingRole.setInstId(INST_A);

        assertThat(permissionRoleService.deletePermissionRoles(List.of(existingRole)))
                .isTrue();
        assertThat(permissionRoleService.deletePermissionRoles(List.of(missingRole)))
                .isFalse();
    }

    @Test
    void protectsRolesByIdAndRoleCodeAndCleansMembersOnDelete() {
        insertRole("protected-by-code", "ROLE_ALL_USER");
        insertRoleMember("protected-by-code-member", "protected-by-code");
        insertRole("ROLE_ADMINISTRATORS", "CUSTOM_ADMIN");
        insertRoleMember("protected-by-id-member", "ROLE_ADMINISTRATORS");

        assertThat(rolesService.deleteById("protected-by-code")).isFalse();
        assertThat(rolesService.deleteById("ROLE_ADMINISTRATORS")).isFalse();
        assertThat(countRole("protected-by-code")).isEqualTo(1);
        assertThat(countRoleMember("protected-by-code")).isEqualTo(1);
        assertThat(countRole("ROLE_ADMINISTRATORS")).isEqualTo(1);
        assertThat(countRoleMember("ROLE_ADMINISTRATORS")).isEqualTo(1);

        insertRole("role-deletable", "CUSTOM_ROLE");
        insertRoleMember("role-deletable-member", "role-deletable");
        assertThat(rolesService.deleteById("role-deletable")).isTrue();
        assertThat(countRole("role-deletable")).isZero();
        assertThat(countRoleMember("role-deletable")).isZero();

        insertRole("role-batch-protected", "ROLE_ADMINISTRATORS");
        insertRole("role-batch-normal", "CUSTOM_BATCH");
        insertRoleMember("role-batch-protected-member", "role-batch-protected");
        insertRoleMember("role-batch-normal-member", "role-batch-normal");

        assertThat(rolesService.deleteBatch(List.of("role-batch-protected",
                "role-batch-normal"))).isTrue();
        assertThat(countRole("role-batch-protected")).isEqualTo(1);
        assertThat(countRoleMember("role-batch-protected")).isEqualTo(1);
        assertThat(countRole("role-batch-normal")).isZero();
        assertThat(countRoleMember("role-batch-normal")).isZero();
    }

    @Test
    void appliesTenantPartitionToGroupRoleAndResourceReads() {
        jdbcTemplate.update("""
                insert into brainid_groups (id, groupname, status, instid)
                values ('group-tenant', 'Tenant Group', 1, ?)
                """, INST_A);
        insertRole("role-tenant", "CUSTOM_ROLE");
        jdbcTemplate.update("""
                insert into brainid_apps
                    (id, appname, loginurl, status, sortindex, instid)
                values ('app-tenant', 'Tenant App', 'https://example.test', 1, 1, ?)
                """, INST_A);
        jdbcTemplate.update("""
                insert into brainid_resources
                    (id, permission, resourcename, status, appid, sortindex, instid)
                values ('resource-tenant', 'resource-tenant', 'Tenant Resource',
                        '1', 'app-tenant', 1, ?)
                """, INST_A);

        assertThat(groupsService.get("group-tenant", INST_A)).isNotNull();
        assertThat(groupsService.get("group-tenant", INST_B)).isNull();
        assertThat(rolesService.get("role-tenant", INST_A)).isNotNull();
        assertThat(rolesService.get("role-tenant", INST_B)).isNull();
        assertThat(resourcesService.get("resource-tenant", INST_A)).isNotNull();
        assertThat(resourcesService.get("resource-tenant", INST_B)).isNull();
    }

    private List<Boolean> runConcurrently(Runnable first, Runnable second) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Boolean> firstResult = executor.submit(() -> runAfterBarrier(first, ready, start));
            Future<Boolean> secondResult = executor.submit(() -> runAfterBarrier(second, ready, start));
            ready.await();
            start.countDown();
            return List.of(firstResult.get(), secondResult.get());
        } finally {
            executor.shutdownNow();
        }
    }

    private boolean runAfterBarrier(Runnable task, CountDownLatch ready, CountDownLatch start) {
        ready.countDown();
        try {
            start.await();
            task.run();
            return true;
        } catch (Exception exception) {
            return false;
        }
    }

    private void insertPermission(String id) {
        jdbcTemplate.update("""
                insert into brainid_permission
                    (id, appid, groupid, resourceid, status, instid)
                values (?, 'app-concurrent', 'group-concurrent', 'resource-concurrent', 1, ?)
                """, id, INST_A);
    }

    private void insertGroupMember(String id) {
        jdbcTemplate.update("""
                insert into brainid_group_member (id, groupid, memberid, type, instid)
                values (?, 'group-concurrent', 'user-concurrent', 'USER', ?)
                """, id, INST_A);
    }

    private void insertRole(String id, String roleCode) {
        jdbcTemplate.update("""
                insert into brainid_roles
                    (id, rolecode, rolename, category, status, appid, instid)
                values (?, ?, ?, 'static', 1, 'app-concurrent', ?)
                """, id, roleCode, "Role " + id, INST_A);
    }

    private void insertRoleMember(String id, String roleId) {
        jdbcTemplate.update("""
                insert into brainid_role_member (id, roleid, memberid, type, instid)
                values (?, ?, 'user-concurrent', 'USER', ?)
                """, id, roleId, INST_A);
    }

    private Integer countRole(String id) {
        return jdbcTemplate.queryForObject(
                "select count(*) from brainid_roles where id = ?", Integer.class, id);
    }

    private Integer countRoleMember(String roleId) {
        return jdbcTemplate.queryForObject(
                "select count(*) from brainid_role_member where roleid = ?",
                Integer.class, roleId);
    }
}
