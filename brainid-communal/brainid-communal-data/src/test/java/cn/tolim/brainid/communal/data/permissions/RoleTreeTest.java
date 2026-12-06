package cn.tolim.brainid.communal.data.permissions;

import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RoleTreeTest {

    @Test
    void aRootRoleOwnsASingleSegmentPath() {
        assertThat(RoleTree.rootPath("role-1")).isEqualTo("/role-1/");
        assertThat(RoleTree.childPath("/role-1/", "role-2"))
                .isEqualTo("/role-1/role-2/");
    }

    @Test
    void aRoleWithoutAStoredPathFallsBackToItsOwnSegment() {
        Roles legacy = role("role-1", null, null);
        Roles stored = role("role-2", "role-1", "/role-1/role-2/");

        assertThat(RoleTree.currentPath(legacy)).isEqualTo("/role-1/");
        assertThat(RoleTree.currentPath(stored)).isEqualTo("/role-1/role-2/");
    }

    @Test
    void aRoleIsItselfAndItsAncestorsDescendant() {
        Roles parent = role("role-1", null, "/role-1/");
        Roles child = role("role-2", "role-1", "/role-1/role-2/");
        Roles other = role("role-3", null, "/role-3/");

        assertThat(RoleTree.isSelfOrDescendant(parent, parent)).isTrue();
        assertThat(RoleTree.isSelfOrDescendant(child, parent)).isTrue();
        assertThat(RoleTree.isSelfOrDescendant(parent, child)).isFalse();
        assertThat(RoleTree.isSelfOrDescendant(other, parent)).isFalse();
    }

    @Test
    void chainIdsKeepThePathOrderFromRootToSelf() {
        assertThat(RoleTree.chainIds("/role-1/role-2/role-3/"))
                .containsExactly("role-1", "role-2", "role-3");
        assertThat(RoleTree.ancestorIds("/role-1/role-2/role-3/"))
                .containsExactly("role-1", "role-2");
        assertThat(RoleTree.ancestorIds("/role-1/")).isEmpty();
    }

    @Test
    void depthCountsEveryRoleOnTheChain() {
        assertThat(RoleTree.depth("/role-1/")).isEqualTo(1);
        assertThat(RoleTree.depth("/role-1/role-2/role-3/")).isEqualTo(3);
        assertThat(RoleTree.depth("/role-1/role-2/role-3/role-4/role-5/"
                + "role-6/role-7/role-8/")).isEqualTo(RoleTree.MAX_DEPTH);
    }

    private static Roles role(String id, String parentId, String codePath) {
        Roles role = new Roles();
        role.setId(id);
        role.setRoleCode(id);
        role.setRoleName("Role " + id);
        role.setParentId(parentId);
        role.setCodePath(codePath);
        return role;
    }
}