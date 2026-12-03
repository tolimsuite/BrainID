package cn.tolim.brainid.communal.data.regression;

import cn.tolim.brainid.communal.data.access.entity.Access;
import cn.tolim.brainid.communal.data.access.mapper.AccessMapper;
import cn.tolim.brainid.communal.data.account.entity.Accounts;
import cn.tolim.brainid.communal.data.account.service.AccountsService;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.authz.service.AuthzResourceService;
import cn.tolim.brainid.communal.data.idm.entity.GroupMember;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.mapper.GroupMemberMapper;
import cn.tolim.brainid.communal.data.permissions.entity.Resources;
import cn.tolim.brainid.communal.data.permissions.entity.RoleMember;
import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.permissions.mapper.RoleMemberMapper;
import cn.tolim.brainid.communal.data.support.AbstractPostgresDataIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class DataTenantIsolationIntegrationTest extends AbstractPostgresDataIntegrationTest {

    private static final String INST_A = "inst-tenant-a";
    private static final String INST_B = "inst-tenant-b";

    @Autowired
    private AccessMapper accessMapper;

    @Autowired
    private GroupMemberMapper groupMemberMapper;

    @Autowired
    private RoleMemberMapper roleMemberMapper;

    @Autowired
    private AuthzResourceService authzResourceService;

    @Autowired
    private AccountsService accountsService;

    @Test
    void listsOnlyAppsNotInGroupWithinTenantAndActive() {
        insertApp("app-member", "Member App", INST_A);
        insertApp("app-free", "Free App", INST_A);
        insertApp("app-inactive", "Inactive App", INST_A);
        insertApp("app-foreign", "Foreign App", INST_B);
        jdbcTemplate.update("""
                update brainid_apps set status = 4 where id = 'app-inactive'
                """);
        insertGroup("group-a", "Group A", INST_A);
        insertGroup("group-b", "Group B", INST_B);
        jdbcTemplate.update("""
                insert into brainid_access (id, groupid, appid, instid)
                values ('access-member', 'group-a', 'app-member', ?),
                       ('access-foreign', 'group-b', 'app-foreign', ?)
                """, INST_A, INST_B);

        Access filter = new Access();
        filter.setInstId(INST_A);
        filter.setGroupId("group-a");

        assertThat(accessMapper.appsNotInGroup(filter))
                .extracting(Access::getId)
                .containsExactly("app-free");
    }

    @Test
    void excludesMembersAndGroupsOutsideTenantOrInactive() {
        insertUser("user-one", "user-one", INST_A, 1, 1);
        insertUser("user-two", "user-two", INST_A, 1, 1);
        insertUser("user-inactive", "user-inactive", INST_A, 1, 4);
        insertUser("user-foreign", "user-foreign", INST_B, 1, 1);
        insertGroup("group-with-member", "Group With Member", INST_A);
        insertGroup("group-empty", "Group Empty", INST_A);
        insertGroup("group-inactive", "Group Inactive", INST_A);
        insertGroup("group-foreign", "Group Foreign", INST_B);
        jdbcTemplate.update("""
                update brainid_groups set status = 4 where id = 'group-inactive'
                """);
        insertGroupMember("gm-one", "group-with-member", "user-one", "USER", INST_A);
        insertGroupMember("gm-foreign", "group-foreign", "user-foreign", "USER", INST_B);

        GroupMember notInFilter = new GroupMember();
        notInFilter.setInstId(INST_A);
        notInFilter.setGroupId("group-with-member");
        assertThat(groupMemberMapper.memberNotIn(notInFilter))
                .extracting(UserInfo::getId)
                .containsExactly("user-two");

        GroupMember noMemberFilter = new GroupMember();
        noMemberFilter.setInstId(INST_A);
        noMemberFilter.setUsername("user-one");
        assertThat(groupMemberMapper.noMember(noMemberFilter))
                .extracting(Groups::getId)
                .containsExactly("group-empty");
    }

    @Test
    void excludesRoleMembersAndRolesOutsideTenantOrInactive() {
        insertUser("user-one", "user-one", INST_A, 1, 1);
        insertUser("user-two", "user-two", INST_A, 1, 1);
        insertUser("user-inactive", "user-inactive", INST_A, 1, 4);
        insertUser("user-foreign", "user-foreign", INST_B, 1, 1);
        insertRole("role-with-member", "Role With Member", "static", "app-a", INST_A);
        insertRole("role-empty", "Role Empty", "static", "app-a", INST_A);
        insertRole("role-inactive", "Role Inactive", "static", "app-a", INST_A);
        insertRole("role-foreign", "Role Foreign", "static", "app-b", INST_B);
        jdbcTemplate.update("""
                update brainid_roles set status = 4 where id = 'role-inactive'
                """);
        insertRoleMember("rm-one", "role-with-member", "user-one", "USER", INST_A);
        insertRoleMember("rm-post-one", "role-with-member", "user-one", "POST", INST_A);
        insertRoleMember("rm-foreign", "role-foreign", "user-foreign", "USER", INST_B);

        RoleMember notInFilter = new RoleMember();
        notInFilter.setInstId(INST_A);
        notInFilter.setRoleId("role-with-member");
        assertThat(roleMemberMapper.memberNotInRole(notInFilter))
                .extracting(UserInfo::getId)
                .containsExactly("user-two");

        RoleMember postNotInFilter = new RoleMember();
        postNotInFilter.setInstId(INST_A);
        postNotInFilter.setRoleId("role-with-member");
        assertThat(roleMemberMapper.memberPostNotInRole(postNotInFilter))
                .extracting(UserInfo::getId)
                .containsExactly("user-two");

        RoleMember noMemberFilter = new RoleMember();
        noMemberFilter.setInstId(INST_A);
        noMemberFilter.setUsername("user-one");
        assertThat(roleMemberMapper.rolesNoMember(noMemberFilter))
                .extracting(Roles::getId)
                .containsExactly("role-empty");
    }

    @Test
    void authorizesResourcesOnlyWithinUserAndAppTenant() {
        insertApp("app-a", "App A", INST_A);
        insertApp("app-b", "App B", INST_B);
        insertGroup("group-all", "All Users", INST_A);
        insertGroup("group-member", "Member Group", INST_A);
        insertGroup("group-foreign", "Foreign Group", INST_B);
        jdbcTemplate.update("""
                update brainid_groups set groupcode = 'ROLE_ALL_USER'
                where id = 'group-all'
                """);
        insertGroupMember("gm-all", "group-all", "user-one", "USER", INST_A);
        insertGroupMember("gm-member", "group-member", "user-one", "USER", INST_A);
        insertGroupMember("gm-foreign", "group-foreign", "user-one", "USER", INST_B);
        insertRole("role-all", "All Users", "static", "app-a", INST_A);
        insertRole("role-member", "Member Role", "static", "app-a", INST_A);
        insertRole("role-foreign", "Foreign Role", "static", "app-b", INST_B);
        jdbcTemplate.update("""
                update brainid_roles set rolecode = 'ROLE_ALL_USER' where id = 'role-all'
                """);
        insertRoleMember("rm-all", "role-all", "user-one", "USER", INST_A);
        insertRoleMember("rm-member", "role-member", "user-one", "USER", INST_A);
        insertRoleMember("rm-foreign", "role-foreign", "user-one", "USER", INST_B);
        insertResource("resource-a", "Resource A", "app-a", INST_A);
        insertResource("resource-b", "Resource B", "app-b", INST_B);
        insertPermission("permission-all", "app-a", "group-all", "resource-a", INST_A);
        insertPermission("permission-member", "app-a", "group-member", "resource-a", INST_A);
        insertPermission("permission-foreign", "app-b", "group-foreign", "resource-b", INST_B);
        insertPermissionRole("permission-role-all", "app-a", "role-all", "resource-a", INST_A);
        insertPermissionRole("permission-role-member", "app-a", "role-member",
                "resource-a", INST_A);
        insertPermissionRole("permission-role-foreign", "app-b", "role-foreign",
                "resource-b", INST_B);

        UserInfo user = new UserInfo();
        user.setId("user-one");
        user.setInstId(INST_A);
        Apps app = new Apps();
        app.setId("app-a");
        app.setInstId(INST_A);

        Set<Resources> resources = authzResourceService.getResourcesBySubject(user, app);

        assertThat(resources).extracting(Resources::getId).containsOnly("resource-a");
    }

    @Test
    void appliesTenantToGenericAccountReadUpdateAndDelete() {
        insertAccount("account-a", "account-a", "app-a", INST_A);
        insertAccount("account-b", "account-b", "app-b", INST_B);

        Accounts loaded = accountsService.get("account-a", INST_A);
        assertThat(loaded).isNotNull();
        assertThat(accountsService.get("account-a", INST_B)).isNull();

        loaded.setDisplayName("Tenant A Updated");
        assertThat(accountsService.update(loaded, INST_B)).isFalse();
        assertThat(accountsService.get("account-a", INST_A).getDisplayName())
                .isEqualTo("Account account-a");
        assertThat(accountsService.update(loaded, INST_A)).isTrue();
        assertThat(accountsService.get("account-a", INST_A).getDisplayName())
                .isEqualTo("Tenant A Updated");

        assertThat(accountsService.delete("account-a", INST_B)).isFalse();
        assertThat(accountsService.get("account-a", INST_A)).isNotNull();
        assertThat(accountsService.delete("account-a", INST_A)).isTrue();
        assertThat(accountsService.get("account-a", INST_A)).isNull();

        Accounts filter = new Accounts();
        filter.setInstId(INST_B);
        assertThat(accountsService.query(filter))
                .extracting(Accounts::getId)
                .containsExactly("account-b");
    }

    private void insertUser(String id, String username, String instId, int sortIndex,
                            int status) {
        jdbcTemplate.update("""
                insert into brainid_userinfo
                    (id, username, password, decipherable, displayname, status,
                     sortindex, instid)
                values (?, ?, 'password', 'password', ?, ?, ?, ?)
                """, id, username, "User " + username, status, sortIndex, instId);
    }

    private void insertApp(String id, String name, String instId) {
        jdbcTemplate.update("""
                insert into brainid_apps
                    (id, appname, loginurl, status, sortindex, instid)
                values (?, ?, 'https://example.test', 1, 1, ?)
                """, id, name, instId);
    }

    private void insertGroup(String id, String name, String instId) {
        jdbcTemplate.update("""
                insert into brainid_groups
                    (id, groupcode, groupname, status, instid)
                values (?, ?, ?, 1, ?)
                """, id, id, name, instId);
    }

    private void insertRole(String id, String name, String category, String appId,
                            String instId) {
        jdbcTemplate.update("""
                insert into brainid_roles
                    (id, rolecode, rolename, category, status, appid, instid)
                values (?, ?, ?, ?, 1, ?, ?)
                """, id, id, name, category, appId, instId);
    }

    private void insertGroupMember(String id, String groupId, String memberId, String type,
                                   String instId) {
        jdbcTemplate.update("""
                insert into brainid_group_member (id, groupid, memberid, type, instid)
                values (?, ?, ?, ?, ?)
                """, id, groupId, memberId, type, instId);
    }

    private void insertRoleMember(String id, String roleId, String memberId, String type,
                                  String instId) {
        jdbcTemplate.update("""
                insert into brainid_role_member (id, roleid, memberid, type, instid)
                values (?, ?, ?, ?, ?)
                """, id, roleId, memberId, type, instId);
    }

    private void insertResource(String id, String name, String appId, String instId) {
        jdbcTemplate.update("""
                insert into brainid_resources
                    (id, permission, resourcename, status, appid, sortindex, instid)
                values (?, ?, ?, '1', ?, 1, ?)
                """, id, id, name, appId, instId);
    }

    private void insertPermission(String id, String appId, String groupId,
                                  String resourceId, String instId) {
        jdbcTemplate.update("""
                insert into brainid_permission
                    (id, appid, groupid, resourceid, status, instid)
                values (?, ?, ?, ?, 1, ?)
                """, id, appId, groupId, resourceId, instId);
    }

    private void insertPermissionRole(String id, String appId, String roleId,
                                      String resourceId, String instId) {
        jdbcTemplate.update("""
                insert into brainid_permission_role
                    (id, appid, roleid, resourceid, status, instid)
                values (?, ?, ?, ?, 1, ?)
                """, id, appId, roleId, resourceId, instId);
    }

    private void insertAccount(String id, String username, String appId, String instId) {
        jdbcTemplate.update("""
                insert into brainid_accounts
                    (id, userid, username, displayname, appid, appname,
                     relatedusername, relatedpassword, status, instid)
                values (?, ?, ?, ?, ?, ?, ?, 'password', 1, ?)
                """, id, "user-" + username, username, "Account " + username,
                appId, "App " + appId, "related-" + username, instId);
    }
}
