package cn.tolim.brainid.communal.data.authz.grant;

import cn.tolim.brainid.communal.data.authz.decision.EffectiveGrant;
import cn.tolim.brainid.communal.data.authz.decision.EffectiveGrantQuery;
import cn.tolim.brainid.communal.data.authz.decision.SourceType;
import cn.tolim.brainid.communal.data.support.AbstractPostgresDataIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIf("cn.tolim.brainid.communal.data.support.PostgresTestEnvironment#externalDatabaseConfigured")
@Tag("database")
class EffectiveGrantQueryIntegrationTest extends AbstractPostgresDataIntegrationTest {

    private static final String INST = "inst-grant";
    private static final String APP = "app-grant";
    private static final String OTHER_APP = "app-other";
    private static final String OTHER_INST = "inst-other";
    private static final String USER = "user-grant";

    @Autowired
    private EffectiveGrantMapper mapper;

    private EffectiveGrantQuery query;

    @BeforeEach
    void setUp() {
        query = new EffectiveGrantQueryImpl(mapper);
    }

    @Test
    void returnsRoleGroupAndDefaultGrantsWithProvenance() {
        insertResource("res-role", "api:order:read", "Order read", "API", APP, INST);
        insertResource("res-group", "feature:order:export", "Order export",
                "FEATURE", APP, INST);
        insertResource("res-role-default", "dataset:order", "Order dataset",
                "DATASET", APP, INST);
        insertResource("res-group-default", "api:report:read", "Report read",
                "API", APP, INST);

        insertRole("role-reader", "CRM_READER", "CRM Reader", 1, APP, INST);
        insertRole("role-all", "ROLE_ALL_USER", "All users", 1, APP, INST);
        insertRole("role-disabled", "CRM_DISABLED", "Disabled", 9, APP, INST);
        insertRoleMember("rm-reader", "role-reader", USER, "USER", INST);
        insertRoleMember("rm-disabled", "role-disabled", USER, "USER", INST);
        insertPermissionRole("pr-reader", "role-reader", "res-role", 1, APP, INST);
        insertPermissionRole("pr-all", "role-all", "res-role-default", 1, APP, INST);
        insertPermissionRole("pr-disabled", "role-disabled",
                "res-role", 1, APP, INST);

        insertGroup("group-crm", "CRM_ADMIN", "CRM Admin", 1, INST);
        insertGroup("group-all", "ROLE_ALL_USER", "All users", 1, INST);
        insertGroup("group-disabled", "CRM_DISABLED", "Disabled", 9, INST);
        insertGroupMember("gm-crm", "group-crm", USER, "USER", INST);
        insertGroupMember("gm-disabled", "group-disabled", USER, "USER", INST);
        insertPermission("permission-group", "group-crm", "res-group", 1, APP, INST);
        insertPermission("permission-group-all", "group-all",
                "res-group-default", 1, APP, INST);
        insertPermission("permission-group-disabled", "group-disabled",
                "res-group", 1, APP, INST);

        List<EffectiveGrant> grants = query.findEffectiveGrants(INST, APP, USER);

        assertThat(grants).extracting(EffectiveGrant::code)
                .containsExactlyInAnyOrder(
                        "api:order:read",
                        "feature:order:export",
                        "dataset:order",
                        "api:report:read");
        assertThat(grants)
                .filteredOn(grant -> grant.source().type() == SourceType.ROLE)
                .extracting(grant -> grant.source().code())
                .containsExactlyInAnyOrder("CRM_READER", "ROLE_ALL_USER");
        assertThat(grants)
                .filteredOn(grant -> grant.source().type() == SourceType.GROUP)
                .extracting(grant -> grant.source().code())
                .containsExactlyInAnyOrder("CRM_ADMIN", "ROLE_ALL_USER");
        assertThat(grants).noneMatch(grant -> grant.code() == null
                || grant.resourceName() == null
                || grant.resourceType() == null);
    }

    @Test
    void filtersByTenantApplicationStatusAndDeduplicates() {
        insertResource("res-a", "api:a:read", "A", "API", APP, INST);
        insertResource("res-b", "api:b:read", "B", "API", OTHER_APP, INST);
        insertResource("res-c", "api:c:read", "C", "API", APP, OTHER_INST);
        insertResource("res-blank", " ", "Blank", "API", APP, INST);

        insertRole("role-a", "ROLE_A", "Role A", 1, APP, INST);
        insertRole("role-b", "ROLE_B", "Role B", 1, OTHER_APP, INST);
        insertRole("role-c", "ROLE_C", "Role C", 1, APP, OTHER_INST);
        insertRoleMember("rm-a", "role-a", USER, "USER", INST);
        insertRoleMember("rm-b", "role-b", USER, "USER", INST);
        insertRoleMember("rm-c", "role-c", USER, "USER", OTHER_INST);
        insertPermissionRole("pr-a", "role-a", "res-a", 1, APP, INST);
        insertPermissionRole("pr-a-duplicate", "role-a", "res-a", 1, APP, INST);
        insertPermissionRole("pr-b", "role-b", "res-b", 1, OTHER_APP, INST);
        insertPermissionRole("pr-c", "role-c", "res-c", 1, APP, OTHER_INST);
        insertPermissionRole("pr-blank", "role-a", "res-blank", 1, APP, INST);

        assertThat(query.findEffectiveGrants(INST, APP, USER))
                .extracting(EffectiveGrant::code)
                .containsExactly("api:a:read");
        assertThat(query.findEffectiveGrants(INST, OTHER_APP, USER))
                .extracting(EffectiveGrant::code)
                .containsExactly("api:b:read");
        assertThat(query.findEffectiveGrants(INST, "app-without-grants", USER)).isEmpty();
        assertThat(query.findEffectiveGrants(OTHER_INST, APP, USER))
                .extracting(EffectiveGrant::code)
                .containsExactly("api:c:read");
        assertThat(query.findEffectiveGrants(INST, APP, "unknown-user")).isEmpty();
    }

    private void insertResource(String id, String permission, String name,
                                String type, String appId, String instId) {
        jdbcTemplate.update("""
                insert into brainid_resources
                    (id, permission, resourcename, resourcetype, status, appid, instid)
                values (?, ?, ?, ?, '1', ?, ?)
                """, id, permission, name, type, appId, instId);
    }

    private void insertRole(String id, String code, String name, int status,
                            String appId, String instId) {
        jdbcTemplate.update("""
                insert into brainid_roles
                    (id, rolecode, rolename, status, appid, instid)
                values (?, ?, ?, ?, ?, ?)
                """, id, code, name, status, appId, instId);
    }

    private void insertRoleMember(String id, String roleId, String memberId,
                                  String type, String instId) {
        jdbcTemplate.update("""
                insert into brainid_role_member
                    (id, roleid, memberid, type, instid)
                values (?, ?, ?, ?, ?)
                """, id, roleId, memberId, type, instId);
    }

    private void insertPermissionRole(String id, String roleId, String resourceId,
                                      int status, String appId, String instId) {
        jdbcTemplate.update("""
                insert into brainid_permission_role
                    (id, appid, roleid, resourceid, status, instid)
                values (?, ?, ?, ?, ?, ?)
                """, id, appId, roleId, resourceId, status, instId);
    }

    private void insertGroup(String id, String code, String name, int status,
                             String instId) {
        jdbcTemplate.update("""
                insert into brainid_groups
                    (id, groupcode, groupname, status, instid)
                values (?, ?, ?, ?, ?)
                """, id, code, name, status, instId);
    }

    private void insertGroupMember(String id, String groupId, String memberId,
                                   String type, String instId) {
        jdbcTemplate.update("""
                insert into brainid_group_member
                    (id, groupid, memberid, type, instid)
                values (?, ?, ?, ?, ?)
                """, id, groupId, memberId, type, instId);
    }

    private void insertPermission(String id, String groupId, String resourceId,
                                  int status, String appId, String instId) {
        jdbcTemplate.update("""
                insert into brainid_permission
                    (id, appid, groupid, resourceid, status, instid)
                values (?, ?, ?, ?, ?, ?)
                """, id, appId, groupId, resourceId, status, instId);
    }
}
