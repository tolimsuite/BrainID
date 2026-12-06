package cn.tolim.brainid.directory;

import java.util.List;

public record DirectorySnapshot(
        List<DirectoryUser> users,
        List<DirectoryGroup> groups,
        List<DirectoryOrganization> organizations) {
}