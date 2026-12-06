package cn.tolim.brainid.communal.data.idm.userops;

import java.util.Set;

public record UserExportCriteria(
        String instId,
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
        Set<String> orgIds) {
}