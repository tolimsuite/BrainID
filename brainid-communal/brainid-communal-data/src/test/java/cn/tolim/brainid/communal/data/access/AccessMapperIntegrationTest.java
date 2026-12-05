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
    void groupFilterSelectsAssignedAndUnassignedApplications() {
        insertApp("app-group", "Group App", INST_A);
        insertApp("app-none", "Unassigned App", INST_A);
        insertGroup("group-a", "Group A", INST_A);
        insertAccess("access-group", "group-a", "app-group", INST_A);

        Access filter = new Access();
        filter.setInstId(INST_A);
        filter.setGroupId("group-a");

        assertThat(accessMapper.appsInGroup(filter))
                .singleElement()
                .satisfies(access -> {
                    assertThat(access.getAppId()).isEqualTo("app-group");
                    assertThat(access.getGroupName()).isEqualTo("Group A");
                });
        assertThat(accessMapper.appsNotInGroup(filter))
                .extracting(Access::getAppId)
                .containsExactly("app-none");
    }

    @Test
    void accessRowsAreScopedToTheTenant() {
        insertApp("app-a", "Instance A App", INST_A);
        insertApp("app-b", "Instance B App", INST_B);
        insertGroup("group-a", "Group A", INST_A);
        insertGroup("group-b", "Group B", INST_B);
        insertAccess("access-a", "group-a", "app-a", INST_A);
        insertAccess("access-b", "group-b", "app-b", INST_B);

        Access tenantA = new Access();
        tenantA.setInstId(INST_A);
        Access tenantB = new Access();
        tenantB.setInstId(INST_B);

        assertThat(accessMapper.appsInGroup(tenantA))
                .extracting(Access::getAppId)
                .containsExactly("app-a");
        assertThat(accessMapper.appsInGroup(tenantB))
                .extracting(Access::getAppId)
                .containsExactly("app-b");
    }

    @Test
    void disabledApplicationsAreExcludedFromBothQueries() {
        insertApp("app-active", "Active App", INST_A);
        insertApp("app-disabled", "Disabled App", INST_A, 4);
        insertAccess("access-active", "group-a", "app-active", INST_A);
        insertAccess("access-disabled", "group-a", "app-disabled", INST_A);

        Access filter = new Access();
        filter.setInstId(INST_A);
        filter.setGroupId("group-a");

        assertThat(accessMapper.appsInGroup(filter))
                .extracting(Access::getAppId)
                .containsExactly("app-active");
        assertThat(accessMapper.appsNotInGroup(filter)).isEmpty();
    }

    @Test
    void deleteAccessRemovesOnlyTheTenantRow() {
        insertApp("app-a", "Instance A App", INST_A);
        insertApp("app-b", "Instance B App", INST_B);
        insertAccess("access-shared", "group-a", "app-a", INST_A);
        insertAccess("access-shared", "group-b", "app-b", INST_B);

        assertThat(accessMapper.deleteAccess("access-shared", INST_A)).isOne();

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from brainid_access where id = 'access-shared'",
                Integer.class))
                .isOne();
        assertThat(jdbcTemplate.queryForObject(
                "select instid from brainid_access where id = 'access-shared'",
                String.class))
                .isEqualTo(INST_B);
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

    private void insertAccess(String id, String groupId, String appId, String instId) {
        jdbcTemplate.update("""
                insert into brainid_access (id, groupid, appid, instid)
                values (?, ?, ?, ?)
                """, id, groupId, appId, instId);
    }
}