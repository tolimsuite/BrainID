package cn.tolim.brainid.mgpt.group;

import java.util.List;

public record GroupTreeNode(
        String id,
        String groupCode,
        String groupName,
        String parentId,
        List<GroupTreeNode> children) {
}