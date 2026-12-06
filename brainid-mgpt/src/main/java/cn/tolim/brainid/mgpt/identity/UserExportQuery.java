package cn.tolim.brainid.mgpt.identity;

public record UserExportQuery(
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
        String tagId,
        String fields) {
}