package cn.tolim.brainid.mgpt.identity;

public record AccountQuery(
        String id,
        String userId,
        String appId,
        String username,
        String displayName,
        String relatedUsername,
        Integer status,
        Integer pageNumber,
        Integer pageSize,
        String sortKey,
        String sortOrder,
        Integer rows,
        Integer startRow) {
}
