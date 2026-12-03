package cn.tolim.brainid.communal.data.authz.access;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.authz.decision.ApplicationAccessResult;
import cn.tolim.brainid.communal.data.authz.decision.DecisionReason;
import cn.tolim.brainid.communal.data.support.AbstractPostgresDataIntegrationTest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApplicationAccessServiceImplTest extends AbstractPostgresDataIntegrationTest {

    private static final String INST_ID = "inst-access";

    @Test
    void openApplicationAllowsActiveUserWithoutAccessRow() {
        insertApp("app-open", INST_ID, "OPEN", 1);
        insertUser("user-open", INST_ID, 1, null);

        ApplicationAccessResult result = service(true)
                .check(INST_ID, "app-open", "user-open", false);

        assertThat(result.allowed()).isTrue();
        assertThat(result.reason()).isNull();
        assertThat(result.application().appId()).isEqualTo("app-open");
    }

    @Test
    void restrictedApplicationDeniesUserWithoutGrant() {
        insertApp("app-restricted", INST_ID, "RESTRICTED", 1);
        insertUser("user-no-grant", INST_ID, 1, null);

        ApplicationAccessResult result = service(true)
                .check(INST_ID, "app-restricted", "user-no-grant", false);

        assertThat(result.allowed()).isFalse();
        assertThat(result.reason()).isEqualTo(DecisionReason.APP_ACCESS_DENIED);
    }

    @Test
    void restrictedApplicationAllowsAllUserAndDirectUserGrants() {
        insertApp("app-all", INST_ID, "RESTRICTED", 1);
        insertApp("app-user", INST_ID, "RESTRICTED", 1);
        insertUser("user-direct", INST_ID, 1, null);
        insertAccess("access-all", "app-all", INST_ID, "ALL", "*", 0, 1);
        insertAccess("access-user", "app-user", INST_ID, "USER", "user-direct", 0, 1);

        ApplicationAccessServiceImpl accessService = service(true);

        assertThat(accessService.check(INST_ID, "app-all", "user-direct", false).allowed())
                .isTrue();
        assertThat(accessService.check(INST_ID, "app-user", "user-direct", false).allowed())
                .isTrue();
    }

    @Test
    void restrictedApplicationAllowsActiveGroupMemberOnly() {
        insertApp("app-group", INST_ID, "RESTRICTED", 1);
        insertUser("user-member", INST_ID, 1, null);
        insertUser("user-outsider", INST_ID, 1, null);
        insertGroup("group-members", INST_ID, 1);
        insertGroupMember("gm-member", "group-members", "user-member", INST_ID);
        insertAccess("access-group", "app-group", INST_ID, "GROUP", "group-members", 0, 1);

        ApplicationAccessServiceImpl accessService = service(true);

        assertThat(accessService.check(INST_ID, "app-group", "user-member", false).allowed())
                .isTrue();
        assertThat(accessService.check(INST_ID, "app-group", "user-outsider", false).reason())
                .isEqualTo(DecisionReason.APP_ACCESS_DENIED);
    }

    @Test
    void inactiveGroupDoesNotGrantAccess() {
        insertApp("app-inactive-group", INST_ID, "RESTRICTED", 1);
        insertUser("user-inactive-group", INST_ID, 1, null);
        insertGroup("group-inactive", INST_ID, 4);
        insertGroupMember("gm-inactive", "group-inactive", "user-inactive-group", INST_ID);
        insertAccess("access-inactive-group", "app-inactive-group", INST_ID,
                "GROUP", "group-inactive", 0, 1);

        ApplicationAccessResult result = service(true)
                .check(INST_ID, "app-inactive-group", "user-inactive-group", false);

        assertThat(result.allowed()).isFalse();
        assertThat(result.reason()).isEqualTo(DecisionReason.APP_ACCESS_DENIED);
    }

    @Test
    void defaultAllUserGroupGrantsWithoutExplicitMembership() {
        insertApp("app-default-group", INST_ID, "RESTRICTED", 1);
        insertUser("user-default-group", INST_ID, 1, null);
        insertGroup("group-all-users", INST_ID, 1);
        jdbcTemplate.update("""
                update brainid_groups set groupcode = 'ROLE_ALL_USER'
                where id = 'group-all-users'
                """);
        insertAccess("access-default-group", "app-default-group", INST_ID,
                "GROUP", "group-all-users", 0, 1);

        assertThat(service(true)
                .check(INST_ID, "app-default-group", "user-default-group", false).allowed())
                .isTrue();
    }

    @Test
    void inactiveAccessRowDoesNotGrantAccess() {
        insertApp("app-inactive-access", INST_ID, "RESTRICTED", 1);
        insertUser("user-inactive-access", INST_ID, 1, null);
        insertAccess("access-deleted", "app-inactive-access", INST_ID,
                "ALL", "*", 0, 9);

        ApplicationAccessResult result = service(true)
                .check(INST_ID, "app-inactive-access", "user-inactive-access", false);

        assertThat(result.allowed()).isFalse();
        assertThat(result.reason()).isEqualTo(DecisionReason.APP_ACCESS_DENIED);
    }

    @Test
    void orgGrantMatchesDepartmentAndOptionallyDescendants() {
        insertApp("app-org-exact", INST_ID, "RESTRICTED", 1);
        insertApp("app-org-tree", INST_ID, "RESTRICTED", 1);
        insertOrganization("org-parent", null, "1/", INST_ID);
        insertOrganization("org-child", "org-parent", "1/2/", INST_ID);
        insertUser("user-child", INST_ID, 1, "org-child");
        insertAccess("access-org-exact", "app-org-exact", INST_ID,
                "ORG", "org-parent", 0, 1);
        insertAccess("access-org-tree", "app-org-tree", INST_ID,
                "ORG", "org-parent", 1, 1);

        ApplicationAccessServiceImpl accessService = service(true);

        assertThat(accessService.check(INST_ID, "app-org-exact", "user-child", false).allowed())
                .isFalse();
        assertThat(accessService.check(INST_ID, "app-org-tree", "user-child", false).allowed())
                .isTrue();
    }

    @Test
    void orgGrantMatchesSameDepartmentWithoutDescendants() {
        insertApp("app-org-same", INST_ID, "RESTRICTED", 1);
        insertOrganization("org-same", null, "1/", INST_ID);
        insertUser("user-same", INST_ID, 1, "org-same");
        insertAccess("access-org-same", "app-org-same", INST_ID,
                "ORG", "org-same", 0, 1);

        assertThat(service(true)
                .check(INST_ID, "app-org-same", "user-same", false).allowed())
                .isTrue();
    }

    @Test
    void orgGrantDoesNotMatchSiblingCodePathPrefix() {
        insertApp("app-org-sibling", INST_ID, "RESTRICTED", 1);
        insertOrganization("org-one", null, "/1", INST_ID);
        insertOrganization("org-ten", null, "/10/", INST_ID);
        insertUser("user-ten", INST_ID, 1, "org-ten");
        insertAccess("access-org-sibling", "app-org-sibling", INST_ID,
                "ORG", "org-one", 1, 1);

        ApplicationAccessResult result = service(true)
                .check(INST_ID, "app-org-sibling", "user-ten", false);

        assertThat(result.allowed()).isFalse();
        assertThat(result.reason()).isEqualTo(DecisionReason.APP_ACCESS_DENIED);
    }

    @Test
    void orgGrantMatchesDescendantsWithAndWithoutTrailingSlash() {
        insertApp("app-org-no-slash", INST_ID, "RESTRICTED", 1);
        insertOrganization("org-root-plain", null, "/1", INST_ID);
        insertOrganization("org-child-plain", "org-root-plain", "/1/10/", INST_ID);
        insertUser("user-child-plain", INST_ID, 1, "org-child-plain");
        insertAccess("access-org-plain", "app-org-no-slash", INST_ID,
                "ORG", "org-root-plain", 1, 1);

        assertThat(service(true)
                .check(INST_ID, "app-org-no-slash", "user-child-plain", false).allowed())
                .isTrue();
    }

    @Test
    void administratorBypassesRestrictedAccessOnlyWhenEnabled() {
        insertApp("app-admin", INST_ID, "RESTRICTED", 1);
        insertUser("user-admin", INST_ID, 1, null);

        assertThat(service(true)
                .check(INST_ID, "app-admin", "user-admin", true).allowed())
                .isTrue();
        assertThat(service(false)
                .check(INST_ID, "app-admin", "user-admin", true).allowed())
                .isFalse();
    }

    @Test
    void disabledApplicationAndUserAreDeniedBeforeAccessEvaluation() {
        insertApp("app-disabled", INST_ID, "OPEN", 4);
        insertUser("user-disabled", INST_ID, 4, null);
        insertApp("app-user-disabled", INST_ID, "OPEN", 1);

        ApplicationAccessServiceImpl accessService = service(true);

        assertThat(accessService.check(INST_ID, "app-disabled", "user-disabled", false).reason())
                .isEqualTo(DecisionReason.APP_DISABLED);
        assertThat(accessService.check(
                INST_ID, "app-user-disabled", "user-disabled", false).reason())
                .isEqualTo(DecisionReason.SUBJECT_DISABLED);
    }

    @Test
    void crossTenantApplicationIsNotFoundAndForeignGrantIsIgnored() {
        insertApp("app-tenant", INST_ID, "RESTRICTED", 1);
        insertUser("user-tenant", INST_ID, 1, null);
        insertAccess("access-foreign", "app-tenant", "inst-foreign",
                "ALL", "*", 0, 1);

        ApplicationAccessServiceImpl accessService = service(true);

        assertThatThrownBy(() -> accessService.check(
                INST_ID, "app-missing", "user-tenant", false))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("app-missing");
        assertThat(accessService.check(INST_ID, "app-tenant", "user-tenant", false).reason())
                .isEqualTo(DecisionReason.APP_ACCESS_DENIED);
    }

    @Test
    void rejectsBlankIdentifiers() {
        ApplicationAccessServiceImpl accessService = service(true);

        assertThatThrownBy(() -> accessService.check(" ", "app", "user", false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("instId");
        assertThatThrownBy(() -> accessService.check(INST_ID, null, "user", false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("appId");
        assertThatThrownBy(() -> accessService.check(INST_ID, "app", "", false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("userId");
    }

    private ApplicationAccessServiceImpl service(boolean administratorBypass) {
        return new ApplicationAccessServiceImpl(jdbcTemplate, administratorBypass);
    }

    private void insertApp(String id, String instId, String accessMode, int status) {
        jdbcTemplate.update("""
                insert into brainid_apps
                    (id, appname, loginurl, status, sortindex, instid,
                     accessmode, datadefault)
                values (?, ?, 'https://example.test', ?, 1, ?, ?, 'ALL')
                """, id, "App " + id, status, instId, accessMode);
    }

    private void insertUser(String id, String instId, int status, String departmentId) {
        jdbcTemplate.update("""
                insert into brainid_userinfo
                    (id, username, password, decipherable, displayname, status,
                     sortindex, instid, departmentid)
                values (?, ?, 'password', 'password', ?, ?, 1, ?, ?)
                """, id, id, "User " + id, status, instId, departmentId);
    }

    private void insertGroup(String id, String instId, int status) {
        jdbcTemplate.update("""
                insert into brainid_groups
                    (id, groupcode, groupname, status, instid)
                values (?, ?, ?, ?, ?)
                """, id, id, "Group " + id, status, instId);
    }

    private void insertGroupMember(String id, String groupId, String memberId, String instId) {
        jdbcTemplate.update("""
                insert into brainid_group_member (id, groupid, memberid, type, instid)
                values (?, ?, ?, 'USER', ?)
                """, id, groupId, memberId, instId);
    }

    private void insertOrganization(
            String id, String parentId, String codePath, String instId) {
        jdbcTemplate.update("""
                insert into brainid_organizations
                    (id, orgname, parentid, codepath, status, instid)
                values (?, ?, ?, ?, 1, ?)
                """, id, "Org " + id, parentId, codePath, instId);
    }

    private void insertAccess(
            String id,
            String appId,
            String instId,
            String subjectType,
            String subjectId,
            int includeDescendants,
            int status) {
        jdbcTemplate.update("""
                insert into brainid_access
                    (id, appid, instid, subject_type, subject_id,
                     include_descendants, status)
                values (?, ?, ?, ?, ?, ?, ?)
                """, id, appId, instId, subjectType, subjectId,
                includeDescendants, status);
    }
}
