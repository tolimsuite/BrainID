package cn.tolim.brainid.communal.data.common.entity;

import java.util.ArrayList;

public class TreeAttributes {

    TreeNode rootNode;

    int nodeCount;

    ArrayList<TreeNode> nodes = new ArrayList<TreeNode>();

    public ArrayList<TreeNode> getNodes() {
        return nodes;
    }

    public void setNodes(ArrayList<TreeNode> nodes) {
        this.nodes = nodes;
    }

    public TreeNode getRootNode() {
        return rootNode;
    }

    public void setRootNode(TreeNode rootNode) {
        this.rootNode = rootNode;
    }

    public int getNodeCount() {
        return nodeCount;
    }

    public void setNodeCount(int nodeCount) {
        this.nodeCount = nodeCount;
    }

    public void addNode(TreeNode treeNode) {
        this.nodes.add(treeNode);
    }

}
