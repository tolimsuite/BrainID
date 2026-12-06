package cn.tolim.brainid.communal.data.permissions;

import cn.tolim.brainid.communal.data.authorization.EffectiveRoleService;
import cn.tolim.brainid.communal.data.permissions.entity.RoleMember;
import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.permissions.mapper.RoleMemberMapper;
import cn.tolim.brainid.communal.data.permissions.service.RolesService;
import cn.tolim.brainid.communal.data.support.AbstractPostgresDataIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RoleGrantIntegrationTest extends AbstractPostgresDataIntegrationTest {

    private static final String INST = "inst-role-grant";
    private static final String APP = "app-role-grant";
    private static final String USER = "user-role-grant";

    @Autowired
    private EffectiveRoleService effectiveRoleService;

    @Autowired
    private RolesService rolesService;

    @Autowired
    private RoleMemberMapper roleMemberMapper;

    @Test
    void aGroupGrantResolvesThroughNestedGroupsAndRoleAncestors() {
        insertUser();
        insertGroup("group-parent", null, "/group-parent/");
        insertGroup("group-child", "group-parent", "/group-parent/group-child/");
        insertGroupMember("gm-child", "group-child", USER, "USER");
        insertRole("role-root", null, "/role-root/");
        insertRole("role-leaf", "role-root", "/role-root/role-leaf/");
        insertRoleMember("rm-group", "role-leaf", "group-parent", "GROUP");

        assertThat(effectiveRoleService.effectiveRoles(INST, APP, USER, null))
                .containsExactlyInAnyOrder("role-root", "role-leaf");
    }

    @Test
    void aDirectUserGrantIsUnchangedAndStillExpandsToAncestors() {
        insertUser();
        insertRole("role-root", null, "/role-root/");
        insertRole("role-leaf", "role-root", "/role-root/role-leaf/");
        insertRole("role-unrelated", null, "/role-unrelated/");
        insertRoleMember("rm-user", "role-leaf", USER, "USER");

        assertThat(effectiveRoleService.effectiveRoles(INST, APP, USER, null))
                .containsExactlyInAnyOrder("role-root", "role-leaf");
        assertThat(rolesService.queryEffectiveRolesByUserId(USER, INST))
                .extracting(Roles::getId)
                .containsExactlyInAnyOrder("role-root", "role-leaf");
    }

    @Test
    void deletingAGroupRevokesItsRoleOnTheNextQuery() {
        insertUser();
        insertGroup("group-member", null, "/group-member/");
        insertGroupMember("gm-user", "group-member", USER, "USER");
        insertRole("role-group", null, "/role-group/");
        insertRoleMember("rm-group", "role-group", "group-member", "GROUP");

        assertThat(effectiveRoleService.effectiveRoles(INST, APP, USER, null))
                .containsExactly("role-group");

        jdbcTemplate.update("delete from brainid_group_member where id = 'gm-user'");

        assertThat(effectiveRoleService.effectiveRoles(INST, APP, USER, null)).isEmpty();
    }

    @Test
    void inheritanceChainReturnsRootToLeafOrder() {
        insertRole("role-root", null, "/role-root/");
        insertRole("role-middle", "role-root", "/role-root/role-middle/");
        insertRole("role-leaf", "role-middle", "/role-root/role-middle/role-leaf/");

        Roles leaf = rolesService.get("role-leaf", INST);

        List<Roles> chain = rolesService.inheritanceChain(leaf, INST);

        assertThat(chain).extracting(Roles::getId)
                .containsExactly("role-root", "role-middle", "role-leaf");
    }

    @Test
    void groupMemberQueriesCoverGroupsAndMemberCount() {
        insertGroup("group-in", null, "/group-in/");
        insertGroup("group-out", null, "/group-out/");
        insertRole("role-1", null, "/role-1/");
        insertRoleMember("rm-group", "role-1", "group-in", "GROUP");

        RoleMember inFilter = new RoleMember();
        inFilter.setInstId(INST);
        inFilter.setRoleId("role-1");
        assertThat(roleMemberMapper.groupInRole(inFilter))
                .extracting(RoleMember::getMemberId)
                .containsExactly("group-in");

        assertThat(roleMemberMapper.groupNotInRole(inFilter))
                .extracting(RoleMember::getMemberId)
                .containsExactly("group-out");

        assertThat(roleMemberMapper.countMembers("role-1", INST)).isEqualTo(1);
    }

    private void insertUser() {
        jdbcTemplate.update("""
                insert into brainid_userinfo
                    (id, username, password, decipherable, displayname, status,
                     sortindex, instid)
                values (?, ?, 'password', 'password', 'Grant User', 1, 1, ?)
                """, USER, USER, INST);
    }

    private void insertGroup(String id, String parentId, String codePath) {
        jdbcTemplate.update("""
                insert into brainid_groups
                    (id, groupcode, groupname, status, parentid, codepath, instid)
                values (?, ?, ?, 1, ?, ?, ?)
                """, id, id, "Group " + id, parentId, codePath, INST);
    }

    private void insertGroupMember(String id, String groupId, String memberId, String type) {
        jdbcTemplate.update("""
                insert into brainid_group_member (id, groupid, memberid, type, instid)
                values (?, ?, ?, ?, ?)
                """, id, groupId, memberId, type, INST);
    }

    private void insertRole(String id, String parentId, String codePath) {
        jdbcTemplate.update("""
                insert into brainid_roles
                    (id, rolecode, rolename, category, status, appid, parentid,
                     codepath, instid)
                values (?, ?, ?, 'static', 1, ?, ?, ?, ?)
                """, id, id, "Role " + id, APP, parentId, codePath, INST);
    }

    private void insertRoleMember(String id, String roleId, String memberId, String type) {
        jdbcTemplate.update("""
                insert into brainid_role_member (id, roleid, memberid, type, instid)
                values (?, ?, ?, ?, ?)
                """, id, roleId, memberId, type, INST);
    }
}