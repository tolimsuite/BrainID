package cn.tolim.brainid.directory;

public record DirectoryOrganization(
        String orgCode,
        String orgName,
        String description,
        String parentCode) {
}