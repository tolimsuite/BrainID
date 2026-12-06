package cn.tolim.brainid.mgpt.identity;

public record UserQuery(
        String id,
        String username,
        String displayName,
        String employeeNumber,
        String userType,
        String departmentId,
        String email,
        String mobile,
        String orgId,
        Integer status,
        Integer pageNumber,
        Integer pageSize,
        String sortKey,
        String sortOrder,
        Integer rows,
        Integer startRow,
        String tagId) {
}
