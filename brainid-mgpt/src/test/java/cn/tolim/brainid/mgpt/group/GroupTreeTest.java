package cn.tolim.brainid.mgpt.group;

import cn.tolim.brainid.communal.data.idm.entity.Groups;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GroupTreeTest {

    @Test
    void aRootGroupOwnsASingleSegmentPath() {
        assertThat(GroupTree.rootPath("group-1")).isEqualTo("/group-1/");
        assertThat(GroupTree.childPath("/group-1/", "group-2")).isEqualTo("/group-1/group-2/");
    }

    @Test
    void aGroupWithoutAStoredPathFallsBackToItsOwnSegment() {
        Groups legacy = group("group-1", null, null);
        Groups stored = group("group-2", null, "/group-1/group-2/");

        assertThat(GroupTree.currentPath(legacy)).isEqualTo("/group-1/");
        assertThat(GroupTree.currentPath(stored)).isEqualTo("/group-1/group-2/");
    }

    @Test
    void aGroupIsItselfAndItsAncestorsDescendant() {
        Groups parent = group("group-1", null, "/group-1/");
        Groups child = group("group-2", "group-1", "/group-1/group-2/");
        Groups other = group("group-3", null, "/group-3/");

        assertThat(GroupTree.isSelfOrDescendant(parent, parent)).isTrue();
        assertThat(GroupTree.isSelfOrDescendant(child, parent)).isTrue();
        assertThat(GroupTree.isSelfOrDescendant(parent, child)).isFalse();
        assertThat(GroupTree.isSelfOrDescendant(other, parent)).isFalse();
    }

    @Test
    void forestNestsChildrenUnderTheirParent() {
        List<GroupTreeNode> forest = GroupTree.forest(List.of(
                group("group-1", null, "/group-1/"),
                group("group-2", "group-1", "/group-1/group-2/"),
                group("group-3", "group-2", "/group-1/group-2/group-3/"),
                group("group-4", null, "/group-4/")));

        assertThat(forest).extracting(GroupTreeNode::id)
                .containsExactly("group-1", "group-4");
        GroupTreeNode root = forest.getFirst();
        assertThat(root.children()).extracting(GroupTreeNode::id).containsExactly("group-2");
        assertThat(root.children().getFirst().children())
                .extracting(GroupTreeNode::id)
                .containsExactly("group-3");
        assertThat(forest.getLast().children()).isEmpty();
    }

    @Test
    void forestPromotesGroupsWhoseParentIsMissing() {
        List<GroupTreeNode> forest = GroupTree.forest(List.of(
                group("group-1", "absent-parent", "/group-1/")));

        assertThat(forest).extracting(GroupTreeNode::id).containsExactly("group-1");
        assertThat(forest.getFirst().parentId()).isEqualTo("absent-parent");
    }

    @Test
    void forestPromotesCyclicGroupsInsteadOfDroppingThem() {
        List<GroupTreeNode> forest = GroupTree.forest(List.of(
                group("group-1", "group-2", "/group-1/"),
                group("group-2", "group-1", "/group-2/"),
                group("group-3", null, "/group-3/")));

        assertThat(forest).extracting(GroupTreeNode::id)
                .containsExactly("group-1", "group-2", "group-3");
        assertThat(forest).allSatisfy(node -> assertThat(node.children()).isEmpty());
    }

    @Test
    void forestKeepsChildrenOfCyclicGroupsUnderTheirDeclaredParent() {
        List<GroupTreeNode> forest = GroupTree.forest(List.of(
                group("group-1", "group-2", "/group-1/"),
                group("group-2", "group-1", "/group-2/"),
                group("group-3", "group-1", "/group-1/group-3/")));

        assertThat(forest).extracting(GroupTreeNode::id).containsExactly("group-1", "group-2");
        GroupTreeNode first = forest.getFirst();
        assertThat(first.children()).extracting(GroupTreeNode::id).containsExactly("group-3");
        assertThat(first.children().getFirst().children()).isEmpty();
    }

    @Test
    void descendantCheckFollowsStoredCodePathsWithoutDatabaseLookups() {
        Groups ancestor = group("group-1", null, "/group-1/");
        Groups middle = group("group-2", "group-1", "/group-1/group-2/");
        Groups leaf = group("group-3", "group-2", "/group-1/group-2/group-3/");
        Groups unrelated = group("group-4", null, "/group-4/");

        assertThat(GroupTree.isSelfOrDescendant(leaf, ancestor)).isTrue();
        assertThat(GroupTree.isSelfOrDescendant(middle, leaf)).isFalse();
        assertThat(GroupTree.isSelfOrDescendant(unrelated, ancestor)).isFalse();
        assertThat(GroupTree.isSelfOrDescendant(ancestor, ancestor)).isTrue();
    }

    private static Groups group(String id, String parentId, String codePath) {
        Groups group = new Groups();
        group.setId(id);
        group.setGroupCode(id);
        group.setGroupName("Group " + id);
        group.setParentId(parentId);
        group.setCodePath(codePath);
        return group;
    }
}
