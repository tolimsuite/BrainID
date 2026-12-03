package cn.tolim.brainid.mgpt.organization;

import java.util.List;

public record TreeAttributesView(
        TreeNodeView rootNode,
        List<TreeNodeView> nodes,
        int nodeCount) {
}
