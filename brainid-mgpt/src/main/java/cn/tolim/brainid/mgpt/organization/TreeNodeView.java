package cn.tolim.brainid.mgpt.organization;

public record TreeNodeView(
        String key,
        String code,
        String title,
        String codePath,
        String namePath,
        String parentKey,
        String parentCode,
        String parentTitle,
        boolean expanded,
        boolean isLeaf,
        OrganizationView attrs) {
}
