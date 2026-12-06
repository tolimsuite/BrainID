package cn.tolim.brainid.sso.directory;

public record DirectoryOrganization(
        String orgCode,
        String orgName,
        String description,
        String parentCode) {
}