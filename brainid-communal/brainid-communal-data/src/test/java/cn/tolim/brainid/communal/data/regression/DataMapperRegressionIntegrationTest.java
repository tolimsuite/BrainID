package cn.tolim.brainid.communal.data.regression;

import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.mapper.GroupsMapper;
import cn.tolim.brainid.communal.data.idm.mapper.UserInfoMapper;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.permissions.entity.Resources;
import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.permissions.mapper.ResourcesMapper;
import cn.tolim.brainid.communal.data.permissions.mapper.RolesMapper;
import cn.tolim.brainid.communal.data.permissions.service.RolesService;
import cn.tolim.brainid.communal.data.support.AbstractPostgresDataIntegrationTest;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroAssociation;
import cn.tolim.brainid.communal.data.synchronizer.service.SynchroAssociationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DataMapperRegressionIntegrationTest extends AbstractPostgresDataIntegrationTest {

    private static final String INST_A = "inst-a";
    private static final String INST_B = "inst-b";

    @Autowired
    private UserInfoMapper userInfoMapper;

    @Autowired
    private GroupsMapper groupsMapper;

    @Autowired
    private RolesMapper rolesMapper;

    @Autowired
    private ResourcesMapper resourcesMapper;

    @Autowired
    private GroupsService groupsService;

    @Autowired
    private RolesService rolesService;

    @Autowired
    private SynchroAssociationService synchroAssociationService;

    @Test
    void filtersAndSortsUsersBySortIndexWithinTenant() {
        insertUser("user-late", "user-late", INST_A, 20, 1, "dept-a");
        insertUser("user-early", "user-early", INST_A, 10, 1, "dept-a");
        insertUser("user-other", "user-other", INST_B, 5, 1, "dept-a");

        UserInfo filter = new UserInfo();
        filter.setInstId(INST_A);
        filter.setDisplayName("User");

        List<UserInfo> rows = userInfoMapper.fetchPageResults(filter);

        assertThat(rows).extracting(UserInfo::getId)
                .containsExactly("user-early", "user-late");
    }

    @Test
    void findsPrimaryDepartmentWithoutMissingAdjunctTable() {
        insertOrg("org-a", "Department A", INST_A);
        insertUser("user-dept", "user-dept", INST_A, 1, 1, "org-a");

        List<cn.tolim.brainid.communal.data.idm.entity.Organizations> departments =
                userInfoMapper.findDeptsByUserId("user-dept");

        assertThat(departments).singleElement()
                .extracting(cn.tolim.brainid.communal.data.idm.entity.Organizations::getId)
                .isEqualTo("org-a");
    }

    @Test
    void unlocksUserUsingExistingPasswordAndUnlockColumns() {
        insertUser("user-locked", "user-locked", INST_A, 1, 1, null);
        jdbcTemplate.update("""
                update brainid_userinfo
                set islocked = 5, badpasswordcount = 3,
                    unlocktime = timestamp '2020-01-01 00:00:00'
                where id = 'user-locked'
                """);
        UserInfo user = new UserInfo();
        user.setId("user-locked");
        user.setInstId(INST_A);
        user.setIsLocked(1);

        userInfoMapper.updateLockout(user);

        assertThat(jdbcTemplate.queryForMap("""
                select islocked, badpasswordcount, unlocktime
                from brainid_userinfo where id = 'user-locked'
                """)).containsEntry("islocked", 1)
                .containsEntry("badpasswordcount", 0);
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from brainid_userinfo
                where id = 'user-locked' and unlocktime > timestamp '2020-01-02 00:00:00'
                """, Integer.class)).isEqualTo(1);
    }

    @Test
    void filtersGroupRoleAndResourceListsByEntityNamesAndTenant() {
        insertApp("app-a", "App A", INST_A);
        insertApp("app-b", "App B", INST_B);
        insertGroup("group-dynamic", "Alpha Dynamic", "dynamic", INST_A);
        insertGroup("group-static", "Beta Static", "static", INST_A);
        insertGroup("group-other", "Alpha Other", "dynamic", INST_B);
        insertRole("role-dynamic", "Alpha Role", "dynamic", "app-a", INST_A);
        insertRole("role-static", "Beta Role", "static", "app-a", INST_A);
        insertRole("role-other", "Alpha Other Role", "dynamic", "app-b", INST_B);
        insertResource("resource-match", "Invoice Approval", "app-a", INST_A, 2);
        insertResource("resource-other-name", "Expense Approval", "app-a", INST_A, 1);
        insertResource("resource-other-tenant", "Invoice Other", "app-b", INST_B, 1);

        Groups groupFilter = new Groups();
        groupFilter.setInstId(INST_A);
        groupFilter.setGroupName("Alpha");
        assertThat(groupsMapper.fetchPageResults(groupFilter))
                .extracting(Groups::getId)
                .containsExactly("group-dynamic");

        Groups dynamicGroupFilter = new Groups();
        dynamicGroupFilter.setInstId(INST_A);
        assertThat(groupsMapper.queryDynamic(dynamicGroupFilter))
                .extracting(Groups::getId)
                .containsExactly("group-dynamic");

        Roles roleFilter = new Roles();
        roleFilter.setInstId(INST_A);
        roleFilter.setRoleName("Alpha");
        assertThat(rolesMapper.fetchPageResults(roleFilter))
                .extracting(Roles::getId)
                .containsExactly("role-dynamic");

        Roles dynamicRoleFilter = new Roles();
        dynamicRoleFilter.setInstId(INST_A);
        assertThat(rolesMapper.queryDynamicRoles(dynamicRoleFilter))
                .extracting(Roles::getId)
                .containsExactly("role-dynamic");

        Resources resourceFilter = new Resources();
        resourceFilter.setInstId(INST_A);
        resourceFilter.setAppId("app-a");
        resourceFilter.setResourceName("Invoice");
        assertThat(resourcesMapper.fetchPageResults(resourceFilter))
                .singleElement()
                .satisfies(resource -> {
                    assertThat(resource.getId()).isEqualTo("resource-match");
                    assertThat(resource.getAppName()).isEqualTo("App A");
                });
    }

    @Test
    void refreshesDynamicMembershipsWithTenantAndTypeAndWithoutDuplicates() {
        insertUser("user-dynamic", "user-dynamic", INST_A, 1, 1, "dept-dynamic");
        insertUser("user-inactive", "user-inactive", INST_A, 2, 4, "dept-dynamic");
        insertUser("user-foreign", "user-foreign", INST_B, 1, 1, "dept-dynamic");
        insertGroup("group-dynamic", "Dynamic Group", "dynamic", INST_A);
        insertRole("role-dynamic", "Dynamic Role", "dynamic", "app-a", INST_A);

        Groups group = new Groups("group-dynamic");
        group.setCategory("dynamic");
        group.setOrgIdsList("dept-dynamic");
        group.setInstId(INST_A);
        groupsService.refreshDynamicGroups(group);
        groupsService.refreshDynamicGroups(group);

        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from brainid_group_member
                where groupid = 'group-dynamic' and instid = ? and type = 'USER-DYNAMIC'
                """, Integer.class, INST_A)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForMap("""
                select id, memberid, instid, type from brainid_group_member
                where groupid = 'group-dynamic'
                """)).containsEntry("memberid", "user-dynamic")
                .containsEntry("instid", INST_A)
                .containsEntry("type", "USER-DYNAMIC")
                .containsEntry("id", "group-dynamicuser-dynamic");

        Roles role = new Roles("role-dynamic");
        role.setCategory("dynamic");
        role.setOrgIdsList("dept-dynamic");
        role.setInstId(INST_A);
        rolesService.refreshDynamicRoles(role);
        rolesService.refreshDynamicRoles(role);

        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from brainid_role_member
                where roleid = 'role-dynamic' and instid = ? and type = 'USER-DYNAMIC'
                """, Integer.class, INST_A)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForMap("""
                select id, memberid, instid, type from brainid_role_member
                where roleid = 'role-dynamic'
                """)).containsEntry("memberid", "user-dynamic")
                .containsEntry("instid", INST_A)
                .containsEntry("type", "USER-DYNAMIC")
                .containsEntry("id", "role-dynamicuser-dynamic");
    }

    @Test
    void findsSyncAssociationsWithMatchingArgumentTypes() {
        insertSynchroAssociation(42, INST_A);
        insertSynchroAssociation(42, INST_B);
        insertSynchroAssociation(43, INST_A);

        assertThat(synchroAssociationService.findBySyncId(42L))
                .extracting(SynchroAssociation::getInstId)
                .containsExactlyInAnyOrder(INST_A, INST_B);
        assertThat(synchroAssociationService.findBySyncId(42L, INST_A))
                .singleElement()
                .extracting(SynchroAssociation::getInstId)
                .isEqualTo(INST_A);
    }

    private void insertUser(String id, String username, String instId, int sortIndex,
                            int status, String departmentId) {
        jdbcTemplate.update("""
                insert into brainid_userinfo
                    (id, username, password, decipherable, displayname, status,
                     sortindex, departmentid, instid)
                values (?, ?, 'password', 'password', ?, ?, ?, ?, ?)
                """, id, username, "User " + username, status, sortIndex, departmentId, instId);
    }

    private void insertOrg(String id, String name, String instId) {
        jdbcTemplate.update("""
                insert into brainid_organizations (id, orgname, status, sortindex, instid)
                values (?, ?, 1, 1, ?)
                """, id, name, instId);
    }

    private void insertApp(String id, String name, String instId) {
        jdbcTemplate.update("""
                insert into brainid_apps
                    (id, appname, loginurl, status, sortindex, instid)
                values (?, ?, 'https://example.test', 1, 1, ?)
                """, id, name, instId);
    }

    private void insertGroup(String id, String name, String category, String instId) {
        jdbcTemplate.update("""
                insert into brainid_groups
                    (id, groupcode, groupname, category, status, instid)
                values (?, ?, ?, ?, 1, ?)
                """, id, id, name, category, instId);
    }

    private void insertRole(String id, String name, String category, String appId,
                            String instId) {
        jdbcTemplate.update("""
                insert into brainid_roles
                    (id, rolecode, rolename, category, status, appid, instid)
                values (?, ?, ?, ?, 1, ?, ?)
                """, id, id, name, category, appId, instId);
    }

    private void insertResource(String id, String name, String appId, String instId,
                                int sortIndex) {
        jdbcTemplate.update("""
                insert into brainid_resources
                    (id, permission, resourcename, status, appid, sortindex, instid)
                values (?, ?, ?, '1', ?, ?, ?)
                """, id, id, name, appId, sortIndex, instId);
    }

    private void insertSynchroAssociation(long syncId, String instId) {
        jdbcTemplate.update("""
                insert into brainid_synchro_association (syncid, instid)
                values (?, ?)
                """, syncId, instId);
    }
}
