package cn.tolim.brainid.mgpt.synchronization;

public record ConnectorQuery(
        String id,
        String connName,
        String scheduler,
        String providerUrl,
        String principal,
        String status,
        Integer pageNumber,
        Integer pageSize,
        String sortKey,
        String sortOrder,
        Integer rows,
        Integer startRow) {
}
