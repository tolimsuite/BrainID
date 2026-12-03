package cn.tolim.brainid.mgpt.synchronization;

public record SynchronizerQuery(
        String id,
        String name,
        String sourceType,
        String status,
        String service,
        Integer pageNumber,
        Integer pageSize,
        String sortKey,
        String sortOrder,
        Integer rows,
        Integer startRow) {
}
