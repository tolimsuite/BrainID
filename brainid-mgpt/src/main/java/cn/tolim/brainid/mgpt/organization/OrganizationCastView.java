package cn.tolim.brainid.mgpt.organization;

public record OrganizationCastView(
        String id,
        String code,
        String name,
        String fullName,
        String parentId,
        String parentName,
        String codePath,
        String namePath,
        long sortIndex,
        int status,
        String provider,
        String orgId,
        String orgParentId,
        String appId,
        String appName,
        String instId,
        String instName) {
}
