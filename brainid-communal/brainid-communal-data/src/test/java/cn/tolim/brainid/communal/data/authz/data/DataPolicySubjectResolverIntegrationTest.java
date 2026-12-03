package cn.tolim.brainid.communal.data.authz.data;

import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationApplication;
import cn.tolim.brainid.communal.data.authz.decision.DataDecision;
import cn.tolim.brainid.communal.data.authz.decision.DataDefault;
import cn.tolim.brainid.communal.data.authz.decision.DataRequest;
import cn.tolim.brainid.communal.data.authz.decision.DataScope;
import cn.tolim.brainid.communal.data.authz.decision.DecisionContext;
import cn.tolim.brainid.communal.data.support.AbstractPostgresDataIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DataPolicySubjectResolverIntegrationTest
        extends AbstractPostgresDataIntegrationTest {

    private static final String INST_ID = "inst-1";
    private static final String APP_ID = "app-1";
    private static final String USER_ID = "u-1";

    @Autowired
    private DataPolicyMapper dataPolicyMapper;

    private DataPolicySubjectResolver resolver;
    private DataPolicyEvaluatorImpl evaluator;

    @BeforeEach
    void createResolver() {
        jdbcTemplate.update("delete from brainid_data_policy");
        resolver = new DataPolicySubjectResolver(jdbcTemplate);
        evaluator = new DataPolicyEvaluatorImpl(
                dataPolicyMapper, new DataPolicyJsonCodec(), resolver);
    }

    @Test
    void findsOnlyActiveRoleAndGroupMembershipsForTheTenantAndApplication() {
        insertRole("r-active", "ACTIVE", 1, APP_ID, INST_ID);
        insertRole("r-dynamic", "DYNAMIC", 1, APP_ID, INST_ID);
        insertRole("r-inactive", "INACTIVE", 9, APP_ID, INST_ID);
        insertRole("r-other-app", "OTHER_APP", 1, "app-2", INST_ID);
        insertRole("r-other-tenant", "OTHER_TENANT", 1, APP_ID, "inst-2");
        insertRole("r-default", "ROLE_ALL_USER", 1, APP_ID, INST_ID);
        insertRoleMember("rm-active", "r-active", USER_ID, "USER", INST_ID);
        insertRoleMember("rm-dynamic", "r-dynamic", USER_ID, "USER-DYNAMIC", INST_ID);
        insertRoleMember("rm-inactive", "r-inactive", USER_ID, "USER", INST_ID);
        insertRoleMember("rm-other-app", "r-other-app", USER_ID, "USER", INST_ID);
        insertRoleMember("rm-other-tenant", "r-other-tenant", USER_ID, "USER", "inst-2");

        insertGroup("g-active", "ACTIVE_GROUP", 1, INST_ID);
        insertGroup("g-default", "ROLE_ALL_USER", 1, INST_ID);
        insertGroup("g-inactive", "INACTIVE_GROUP", 9, INST_ID);
        insertGroup("g-other-tenant", "OTHER_TENANT_GROUP", 1, "inst-2");
        insertGroupMember("gm-active", "g-active", USER_ID, "USER", INST_ID);
        insertGroupMember("gm-inactive", "g-inactive", USER_ID, "USER", INST_ID);
        insertGroupMember("gm-other-tenant", "g-other-tenant", USER_ID, "USER", "inst-2");

        assertThat(resolver.findActiveRoleIds(INST_ID, APP_ID, USER_ID))
                .containsExactlyInAnyOrder("r-active", "r-dynamic", "r-default");
        assertThat(resolver.findActiveGroupIds(INST_ID, USER_ID))
                .containsExactlyInAnyOrder("g-active", "g-default");
    }

    @Test
    void resolvesActiveDepartmentTreeAndEnforcesTheLimit() {
        insertOrganization("o-root", "Root", "/1/", 1, INST_ID);
        insertOrganization("o-child", "Child", "/1/2/", 1, INST_ID);
        insertOrganization("o-grand", "Grand", "/1/2/3/", 1, INST_ID);
        insertOrganization("o-other", "Other", "/9/", 1, INST_ID);
        insertOrganization("o-inactive", "Inactive", "/1/4/", 9, INST_ID);
        insertOrganization("o-other-tenant", "Other Tenant", "/1/5/", 1, "inst-2");

        DataPolicySubjectResolver.OrganizationPath root =
                resolver.findOrganization(INST_ID, "o-root");

        assertThat(root).isNotNull();
        assertThat(root.codePath()).isEqualTo("/1/");
        assertThat(resolver.findDescendantOrganizationIds(INST_ID, root.codePath(), 2000))
                .containsExactly("o-root", "o-child", "o-grand", "o-inactive");
        assertThat(resolver.findOrganization(INST_ID, "o-inactive")).isNotNull();
        assertThat(resolver.findOrganization("inst-2", "o-root")).isNull();

        assertThatThrownBy(() ->
                resolver.findDescendantOrganizationIds(INST_ID, root.codePath(), 2))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("2");
    }

    @Test
    void descendantLookupUsesCodePathSegmentBoundaries() {
        insertOrganization("o-one", "One", "/1/", 1, INST_ID);
        insertOrganization("o-one-child", "One Child", "/1/10/", 1, INST_ID);
        insertOrganization("o-ten", "Ten", "/10/", 1, INST_ID);
        insertOrganization("o-prefix-sibling", "Prefix Sibling", "/1x/", 1, INST_ID);

        assertThat(resolver.findDescendantOrganizationIds(INST_ID, "/1", 2000))
                .containsExactly("o-one", "o-one-child");
        assertThat(resolver.findDescendantOrganizationIds(INST_ID, "/1/", 2000))
                .containsExactly("o-one", "o-one-child");
    }

    @Test
    void evaluatesOnlyActivePoliciesFromTheTenantAndApplication() {
        insertPolicy("p-self", INST_ID, APP_ID, "SELF", "ALLOW", 1);
        insertPolicy("p-other-tenant", "inst-2", APP_ID, "ALL", "DENY", 1);
        insertPolicy("p-other-app", INST_ID, "app-2", "ALL", "DENY", 1);
        insertPolicy("p-inactive", INST_ID, APP_ID, "ALL", "DENY", 9);

        AuthorizationApplication application = new AuthorizationApplication(
                APP_ID, "Orders", INST_ID, AccessMode.RESTRICTED, DataDefault.NONE, 1);
        DecisionContext context = new DecisionContext(
                APP_ID,
                INST_ID,
                USER_ID,
                "alice",
                "Alice",
                "d-1",
                null,
                false,
                true);

        DataDecision decision = evaluator.evaluate(
                context,
                application,
                new DataRequest("order", "read", List.of()));

        assertThat(decision.allowed()).isTrue();
        assertThat(decision.obligation().scope()).isEqualTo(DataScope.SELF);
        assertThat(decision.obligation().rowFilter().field()).isEqualTo("owner_id");
    }

    @Test
    void persistsNoneScopeThroughTheMapper() {
        DataPolicy policy = new DataPolicy();
        policy.setId("p-none");
        policy.setInstId(INST_ID);
        policy.setAppId(APP_ID);
        policy.setDataset("order");
        policy.setScope("NONE");
        policy.setSubjectType("ALL");
        policy.setSubjectId("*");
        policy.setEffect("ALLOW");

        assertThat(dataPolicyMapper.insert(policy)).isEqualTo(1);
        assertThat(dataPolicyMapper.findDataPolicy("p-none", INST_ID).getScope())
                .isEqualTo("NONE");

        policy.setEffect("DENY");
        assertThat(dataPolicyMapper.updateDataPolicy(policy)).isEqualTo(1);
        DataPolicy updated = dataPolicyMapper.findDataPolicy("p-none", INST_ID);
        assertThat(updated.getScope()).isEqualTo("NONE");
        assertThat(updated.getEffect()).isEqualTo("DENY");
    }

    private void insertRole(
            String id,
            String code,
            int status,
            String appId,
            String instId) {
        jdbcTemplate.update("""
                insert into brainid_roles
                    (id, rolecode, rolename, status, appid, instid)
                values (?, ?, ?, ?, ?, ?)
                """, id, code, code, status, appId, instId);
    }

    private void insertRoleMember(
            String id,
            String roleId,
            String memberId,
            String type,
            String instId) {
        jdbcTemplate.update("""
                insert into brainid_role_member
                    (id, roleid, memberid, type, instid)
                values (?, ?, ?, ?, ?)
                """, id, roleId, memberId, type, instId);
    }

    private void insertGroup(
            String id,
            String code,
            int status,
            String instId) {
        jdbcTemplate.update("""
                insert into brainid_groups
                    (id, groupcode, groupname, status, instid)
                values (?, ?, ?, ?, ?)
                """, id, code, code, status, instId);
    }

    private void insertGroupMember(
            String id,
            String groupId,
            String memberId,
            String type,
            String instId) {
        jdbcTemplate.update("""
                insert into brainid_group_member
                    (id, groupid, memberid, type, instid)
                values (?, ?, ?, ?, ?)
                """, id, groupId, memberId, type, instId);
    }

    private void insertOrganization(
            String id,
            String name,
            String codePath,
            int status,
            String instId) {
        jdbcTemplate.update("""
                insert into brainid_organizations
                    (id, orgname, codepath, status, instid)
                values (?, ?, ?, ?, ?)
                """, id, name, codePath, status, instId);
    }

    private void insertPolicy(
            String id,
            String instId,
            String appId,
            String scope,
            String effect,
            int status) {
        jdbcTemplate.update("""
                insert into brainid_data_policy
                    (id, instid, appid, dataset, scope, action,
                     subject_type, subject_id, effect, priority, status)
                values (?, ?, ?, 'order', ?, '*', 'ALL', '*', ?, 100, ?)
                """, id, instId, appId, scope, effect, status);
    }
}
