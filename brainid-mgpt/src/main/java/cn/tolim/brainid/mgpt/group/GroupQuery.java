package cn.tolim.brainid.mgpt.group;

public record GroupQuery(
        String id,
        String groupName,
        String category,
        String name,
        Integer pageNumber,
        Integer pageSize,
        String sortKey,
        String sortOrder,
        Integer rows,
        Integer startRow,
        String parentId) {
}