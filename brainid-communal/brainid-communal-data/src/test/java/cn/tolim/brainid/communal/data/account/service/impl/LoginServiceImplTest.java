package cn.tolim.brainid.communal.data.account.service.impl;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.support.AbstractPostgresDataIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class LoginServiceImplTest extends AbstractPostgresDataIntegrationTest {

    private static final String INST_ID = "inst-login";
    private static final String OTHER_INST_ID = "inst-other";

    @Test
    void includesOpenApplicationWithoutAccessRow() {
        insertApp("app-open", INST_ID, "OPEN", 1);
        insertUser("user-open", INST_ID, null, 1);

        Set<GrantedAuthority> apps = loginService().queryAuthorizedApps(
                user("user-open", INST_ID, null, 1), false);

        assertThat(apps).extracting(GrantedAuthority::getAuthority)
                .containsExactly("app-open");
    }

    @Test
    void includesRestrictedAllAndDirectUserGrants() {
        insertApp("app-all", INST_ID, "RESTRICTED", 1);
        insertApp("app-user", INST_ID, "RESTRICTED", 1);
        insertUser("user-direct", INST_ID, null, 1);
        insertAccess("access-all", "app-all", INST_ID, "ALL", "*", 0, 1);
        insertAccess("access-user", "app-user", INST_ID, "USER", "user-direct", 0, 1);

        Set<GrantedAuthority> apps = loginService().queryAuthorizedApps(
                user("user-direct", INST_ID, null, 1), false);

        assertThat(apps).extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("app-all", "app-user");
    }

    @Test
    void includesGroupMembershipAndDefaultAllUserGroup() {
        insertApp("app-member", INST_ID, "RESTRICTED", 1);
        insertApp("app-default", INST_ID, "RESTRICTED", 1);
        insertUser("user-member", INST_ID, null, 1);
        insertGroup("group-members", "GROUP_MEMBERS", INST_ID, 1);
        insertGroup("group-default", "ROLE_ALL_USER", INST_ID, 1);
        insertGroupMember("gm-member", "group-members", "user-member", INST_ID);
        insertAccess("access-member", "app-member", INST_ID,
                "GROUP", "group-members", 0, 1);
        insertAccess("access-default", "app-default", INST_ID,
                "GROUP", "group-default", 0, 1);

        Set<GrantedAuthority> apps = loginService().queryAuthorizedApps(
                user("user-member", INST_ID, null, 1), false);

        assertThat(apps).extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("app-member", "app-default");
    }

    @Test
    void includesOrganizationGrantWithDescendants() {
        insertApp("app-org", INST_ID, "RESTRICTED", 1);
        insertOrganization("org-root", null, "/1", INST_ID);
        insertOrganization("org-child", "org-root", "/1/10/", INST_ID);
        insertUser("user-org", INST_ID, "org-child", 1);
        insertAccess("access-org", "app-org", INST_ID,
                "ORG", "org-root", 1, 1);

        Set<GrantedAuthority> apps = loginService().queryAuthorizedApps(
                user("user-org", INST_ID, "org-child", 1), false);

        assertThat(apps).extracting(GrantedAuthority::getAuthority)
                .containsExactly("app-org");
    }

    @Test
    void organizationGrantDoesNotMatchSiblingPrefix() {
        insertApp("app-org", INST_ID, "RESTRICTED", 1);
        insertOrganization("org-root", null, "/1", INST_ID);
        insertOrganization("org-ten", null, "/10/", INST_ID);
        insertUser("user-ten", INST_ID, "org-ten", 1);
        insertAccess("access-org", "app-org", INST_ID,
                "ORG", "org-root", 1, 1);

        Set<GrantedAuthority> apps = loginService().queryAuthorizedApps(
                user("user-ten", INST_ID, "org-ten", 1), false);

        assertThat(apps).isEmpty();
    }

    @Test
    void excludesCrossTenantAndInactiveResources() {
        insertApp("app-open", INST_ID, "OPEN", 1);
        insertApp("app-disabled", INST_ID, "RESTRICTED", 4);
        insertApp("app-inactive-access", INST_ID, "RESTRICTED", 1);
        insertApp("app-inactive-group", INST_ID, "RESTRICTED", 1);
        insertApp("app-foreign", OTHER_INST_ID, "OPEN", 1);
        insertUser("user-active", INST_ID, null, 1);
        insertGroup("group-active", "GROUP_ACTIVE", INST_ID, 1);
        insertGroup("group-inactive", "GROUP_INACTIVE", INST_ID, 4);
        insertGroupMember("gm-active", "group-active", "user-active", INST_ID);
        insertGroupMember("gm-inactive", "group-inactive", "user-active", INST_ID);
        insertAccess("access-disabled", "app-disabled", INST_ID, "ALL", "*", 0, 1);
        insertAccess("access-inactive", "app-inactive-access", INST_ID, "ALL", "*", 0, 9);
        insertAccess("access-inactive-group", "app-inactive-group", INST_ID,
                "GROUP", "group-inactive", 0, 1);
        jdbcTemplate.update("""
                insert into brainid_access
                    (id, appid, instid, subject_type, subject_id,
                     include_descendants, status)
                values ('access-foreign', 'app-open', ?, 'ALL', '*', 0, 1)
                """, OTHER_INST_ID);

        Set<GrantedAuthority> apps = loginService().queryAuthorizedApps(
                user("user-active", INST_ID, null, 1), false);

        assertThat(apps).extracting(GrantedAuthority::getAuthority)
                .containsExactly("app-open");
    }

    @Test
    void returnsNoAppsForDisabledUser() {
        insertApp("app-all", INST_ID, "RESTRICTED", 1);
        insertUser("user-disabled", INST_ID, null, 4);
        insertAccess("access-all", "app-all", INST_ID, "ALL", "*", 0, 1);

        Set<GrantedAuthority> apps = loginService().queryAuthorizedApps(
                user("user-disabled", INST_ID, null, 4), false);

        assertThat(apps).isEmpty();
    }

    @Test
    void administratorBypassIncludesRestrictedAppsOnlyWhenEnabled() {
        insertApp("app-restricted", INST_ID, "RESTRICTED", 1);
        insertUser("user-admin", INST_ID, null, 1);
        LoginServiceImpl loginService = loginService();

        assertThat(loginService.queryAuthorizedApps(
                user("user-admin", INST_ID, null, 1), true))
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("app-restricted");

        loginService.administratorBypass = false;
        assertThat(loginService.queryAuthorizedApps(
                user("user-admin", INST_ID, null, 1), true))
                .isEmpty();
    }

    @Test
    void findReturnsTheSingleMatchingUser() {
        insertUser("user-unique", INST_ID, null, 1);

        assertThat(loginService().find("user-unique", "")).isNotNull();
        assertThat(loginService().find("user-unique", "").getUsername())
                .isEqualTo("user-unique");
    }

    @Test
    void findFailsClosedWhenTheLookupIsAmbiguousAcrossTenants() {
        jdbcTemplate.update("""
                insert into brainid_userinfo
                    (id, username, password, decipherable, displayname, status,
                     sortindex, instid)
                values ('user-ambiguous-a', 'ambiguous', 'password', 'password',
                        'Ambiguous A', 1, 1, ?)
                """, INST_ID);
        jdbcTemplate.update("""
                insert into brainid_userinfo
                    (id, username, password, decipherable, displayname, status,
                     sortindex, instid)
                values ('user-ambiguous-b', 'ambiguous', 'password', 'password',
                        'Ambiguous B', 1, 1, ?)
                """, OTHER_INST_ID);

        assertThat(loginService().find("ambiguous", "")).isNull();
    }

    private LoginServiceImpl loginService() {
        LoginServiceImpl loginService = new LoginServiceImpl();
        loginService.jdbcTemplate = jdbcTemplate;
        return loginService;
    }

    private UserInfo user(String id, String instId, String departmentId, int status) {
        UserInfo user = new UserInfo();
        user.setId(id);
        user.setUsername(id);
        user.setInstId(instId);
        user.setDepartmentId(departmentId);
        user.setStatus(status);
        return user;
    }

    private void insertApp(String id, String instId, String accessMode, int status) {
        jdbcTemplate.update("""
                insert into brainid_apps
                    (id, appname, loginurl, status, sortindex, instid,
                     accessmode, datadefault)
                values (?, ?, 'https://example.test', ?, 1, ?, ?, 'ALL')
                """, id, "App " + id, status, instId, accessMode);
    }

    private void insertUser(String id, String instId, String departmentId, int status) {
        jdbcTemplate.update("""
                insert into brainid_userinfo
                    (id, username, password, decipherable, displayname, status,
                     sortindex, instid, departmentid)
                values (?, ?, 'password', 'password', ?, ?, 1, ?, ?)
                """, id, id, "User " + id, status, instId, departmentId);
    }

    private void insertGroup(String id, String groupCode, String instId, int status) {
        jdbcTemplate.update("""
                insert into brainid_groups
                    (id, groupcode, groupname, status, instid)
                values (?, ?, ?, ?, ?)
                """, id, groupCode, "Group " + id, status, instId);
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
