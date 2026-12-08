package cn.tolim.brainid.protocol.scim.domain;

import java.util.List;

public record ScimGroupDraft(String displayName, List<Long> memberIds) {

    public ScimGroupDraft {
        if (memberIds == null) {
            throw new IllegalArgumentException("memberIds must not be null");
        }
        memberIds = List.copyOf(memberIds);
    }
}