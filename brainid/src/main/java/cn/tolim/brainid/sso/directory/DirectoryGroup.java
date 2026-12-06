package cn.tolim.brainid.sso.directory;

import java.util.List;

public record DirectoryGroup(
        String groupCode,
        String groupName,
        String description,
        List<String> memberUsernames,
        String category) {
}