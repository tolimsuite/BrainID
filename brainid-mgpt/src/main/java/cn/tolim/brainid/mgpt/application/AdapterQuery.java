package cn.tolim.brainid.mgpt.application;

public record AdapterQuery(
        String id,
        Integer sortIndex,
        String createdBy,
        String createdDate,
        String modifiedBy,
        String modifiedDate,
        String description,
        String name,
        String protocol,
        String adapter,
        Integer pageNumber,
        Integer pageSize,
        String sortKey,
        String sortOrder,
        Integer rows,
        Integer startRow) {
}
