package cn.tolim.brainid.mgpt.config;

public record SocialProviderQuery(
        String id,
        String provider,
        String providerName,
        String display,
        Integer status,
        String instId,
        Integer pageNumber,
        Integer pageSize,
        String sortKey,
        String sortOrder,
        Integer rows,
        Integer startRow) {
}
