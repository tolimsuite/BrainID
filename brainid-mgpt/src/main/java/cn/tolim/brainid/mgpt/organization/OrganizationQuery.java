package cn.tolim.brainid.mgpt.organization;

public record OrganizationQuery(
        String id,
        String orgName,
        String parentId,
        String parentName,
        String name,
        Integer pageNumber,
        Integer pageSize,
        String sortKey,
        String sortOrder,
        Integer rows,
        Integer startRow) {
}
