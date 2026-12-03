package cn.tolim.brainid.communal.data.access;

import cn.tolim.brainid.communal.data.access.entity.Access;
import cn.tolim.brainid.communal.data.access.mapper.AccessMapper;
import cn.tolim.brainid.communal.data.support.AbstractPostgresDataIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

class AccessMapperIntegrationTest extends AbstractPostgresDataIntegrationTest {

    private static final String INST_A = "inst-access-a";
    private static final String INST_B = "inst-access-b";

    @Autowired
    private AccessMapper accessMapper;

    @Test
    void filtersAllGroupUserAndOrgSubjectsForBothQueries() {
        insertApp("app-all", "All App", INST_A);
        insertApp("app-group", "Group App", INST_A);
        insertApp("app-user", "User App", INST_A);
        insertApp("app-org", "Org App", INST_A);
        insertApp("app-none", "Unassigned App", INST_A);
        insertGroup("group-a", "Group A", INST_A);
        insertOrganization("org-a", "Organization A", "/1/", INST_A);
        insertAccess("access-all", null, "app-all", "ALL", "*", 0, 1, INST_A);
        insertAccess("access-group", "group-a", "app-group", "GROUP", "group-a", 0, 1, INST_A);
        insertAccess("access-user", null, "app-user", "USER", "user-a", 0, 1, INST_A);
        insertAccess("access-org", null, "app-org", "ORG", "org-a", 0, 1, INST_A);

        assertThat(accessMapper.appsInGroup(subject("ALL", "*", 0)))
                .singleElement()
                .satisfies(access -> {
                    assertThat(access.getAppId()).isEqualTo("app-all");
                    assertThat(access.getSubjectType()).isEqualTo("ALL");
                    assertThat(access.getSubjectId()).isEqualTo("*");
                    assertThat(access.getStatus()).isEqualTo(1);
                });
        assertThat(accessMapper.appsInGroup(subject("GROUP", "group-a", 0)))
                .singleElement()
                .satisfies(access -> {
                    assertThat(access.getAppId()).isEqualTo("app-group");
                    assertThat(access.getGroupName()).isEqualTo("Group A");
                });
        assertThat(accessMapper.appsInGroup(subject("USER", "user-a", 0)))
                .singleElement()
                .extracting(Access::getAppId)
                .isEqualTo("app-user");
        assertThat(accessMapper.appsInGroup(subject("ORG", "org-a", 0)))
                .singleElement()
                .extracting(Access::getAppId)
                .isEqualTo("app-org");

        assertThat(accessMapper.appsNotInGroup(subject("ALL", "*", 0)))
                .extracting(Access::getAppId)
                .containsExactlyInAnyOrder("app-group", "app-user", "app-org", "app-none");
        assertThat(accessMapper.appsNotInGroup(subject("GROUP", "group-a", 0)))
                .extracting(Access::getAppId)
                .containsExactlyInAnyOrder("app-all", "app-user", "app-org", "app-none");
        assertThat(accessMapper.appsNotInGroup(subject("USER", "user-a", 0)))
                .extracting(Access::getAppId)
                .containsExactlyInAnyOrder("app-all", "app-group", "app-org", "app-none");
        assertThat(accessMapper.appsNotInGroup(subject("ORG", "org-a", 0)))
                .extracting(Access::getAppId)
                .containsExactlyInAnyOrder("app-all", "app-group", "app-user", "app-none");
    }

    @Test
    void includesAncestorOrganizationCoverageOnlyWhenRequested() {
        insertOrganization("org-root", "Root", "/1/", INST_A);
        insertOrganization("org-child", "Child", "/1/2/", INST_A);
        insertOrganization("org-grandchild", "Grandchild", "/1/2/3/", INST_A);
        insertOrganization("org-sibling", "Sibling", "/10/", INST_A);
        insertApp("app-covered", "Covered App", INST_A);
        insertAccess("access-covered", null, "app-covered", "ORG", "org-root", 1, 1, INST_A);

        assertThat(accessMapper.appsInGroup(subject("ORG", "org-root", 0)))
                .extracting(Access::getAppId)
                .containsExactly("app-covered");
        assertThat(accessMapper.appsInGroup(subject("ORG", "org-child", 0))).isEmpty();
        assertThat(accessMapper.appsInGroup(subject("ORG", "org-child", 1)))
                .extracting(Access::getAppId)
                .containsExactly("app-covered");
        assertThat(accessMapper.appsInGroup(subject("ORG", "org-grandchild", 1)))
                .extracting(Access::getAppId)
                .containsExactly("app-covered");
        assertThat(accessMapper.appsInGroup(subject("ORG", "org-sibling", 1))).isEmpty();

        assertThat(accessMapper.appsNotInGroup(subject("ORG", "org-child", 0)))
                .extracting(Access::getAppId)
                .containsExactly("app-covered");
        assertThat(accessMapper.appsNotInGroup(subject("ORG", "org-child", 1))).isEmpty();
        assertThat(accessMapper.appsNotInGroup(subject("ORG", "org-sibling", 1)))
                .extracting(Access::getAppId)
                .containsExactly("app-covered");
    }

    @Test
    void rootOrEmptyCodePathDoesNotCoverDescendants() {
        insertOrganization("org-empty-root", "Empty Root", "/", INST_A);
        insertOrganization("org-child", "Child", "/1/", INST_A);
        insertApp("app-root", "Root App", INST_A);
        insertAccess(
                "access-root", null, "app-root", "ORG", "org-empty-root", 1, 1, INST_A);

        assertThat(accessMapper.appsInGroup(subject("ORG", "org-empty-root", 0)))
                .extracting(Access::getAppId)
                .containsExactly("app-root");
        assertThat(accessMapper.appsInGroup(subject("ORG", "org-child", 1))).isEmpty();
        assertThat(accessMapper.appsNotInGroup(subject("ORG", "org-child", 1)))
                .extracting(Access::getAppId)
                .containsExactly("app-root");
    }

    @Test
    void noSubjectReturnsAllAccessRowsAndAllEnabledApps() {
        insertApp("app-active", "Active App", INST_A);
        insertApp("app-disabled", "Disabled App", INST_A, 4);
        insertApp("app-foreign", "Foreign App", INST_B);
        insertAccess("access-active", null, "app-active", "ALL", "*", 0, 1, INST_A);
        insertAccess("access-disabled", null, "app-disabled", "ALL", "*", 0, 1, INST_A);
        insertAccess("access-inactive", null, "app-active", "USER", "user-a", 0, 9, INST_A);
        insertAccess("access-foreign", null, "app-foreign", "ALL", "*", 0, 1, INST_B);

        Access noSubject = new Access();
        noSubject.setInstId(INST_A);

        assertThat(accessMapper.appsInGroup(noSubject))
                .extracting(Access::getId)
                .containsExactly("access-active");
        assertThat(accessMapper.appsNotInGroup(noSubject))
                .extracting(Access::getAppId)
                .containsExactly("app-active");
        assertThat(accessMapper.appsInGroup(subject("USER", "user-a", 0))).isEmpty();
        assertThat(accessMapper.appsNotInGroup(subject("USER", "user-a", 0)))
                .extracting(Access::getAppId)
                .containsExactly("app-active");
    }

    @Test
    void legacyGroupIdStillFiltersTheActiveGroupSubject() {
        insertApp("app-group", "Group App", INST_A);
        insertApp("app-other", "Other App", INST_A);
        insertGroup("group-a", "Group A", INST_A);
        insertAccess("access-group", "group-a", "app-group", "GROUP", "group-a", 0, 1, INST_A);

        Access filter = new Access();
        filter.setInstId(INST_A);
        filter.setGroupId("group-a");

        assertThat(accessMapper.appsInGroup(filter))
                .extracting(Access::getAppId)
                .containsExactly("app-group");
        assertThat(accessMapper.appsNotInGroup(filter))
                .extracting(Access::getAppId)
                .containsExactly("app-other");
    }

    private Access subject(String subjectType, String subjectId, int includeDescendants) {
        Access filter = new Access();
        filter.setInstId(INST_A);
        filter.setSubjectType(subjectType);
        filter.setSubjectId(subjectId);
        filter.setIncludeDescendants(includeDescendants);
        return filter;
    }

    private void insertApp(String id, String name, String instId) {
        insertApp(id, name, instId, 1);
    }

    private void insertApp(String id, String name, String instId, int status) {
        jdbcTemplate.update("""
                insert into brainid_apps
                    (id, appname, loginurl, status, sortindex, instid)
                values (?, ?, 'https://example.test', ?, 1, ?)
                """, id, name, status, instId);
    }

    private void insertGroup(String id, String name, String instId) {
        jdbcTemplate.update("""
                insert into brainid_groups
                    (id, groupcode, groupname, status, instid)
                values (?, ?, ?, 1, ?)
                """, id, id, name, instId);
    }

    private void insertOrganization(String id, String name, String codePath, String instId) {
        jdbcTemplate.update("""
                insert into brainid_organizations
                    (id, orgname, codepath, status, sortindex, instid)
                values (?, ?, ?, 1, 1, ?)
                """, id, name, codePath, instId);
    }

    private void insertAccess(String id, String groupId, String appId, String subjectType,
                              String subjectId, int includeDescendants, int status,
                              String instId) {
        jdbcTemplate.update("""
                insert into brainid_access
                    (id, groupid, appid, instid, subject_type, subject_id,
                     include_descendants, status)
                values (?, ?, ?, ?, ?, ?, ?, ?)
                """, id, groupId, appId, instId, subjectType, subjectId,
                includeDescendants, status);
    }
}
