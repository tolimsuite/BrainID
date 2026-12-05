package cn.tolim.brainid.platform.sdk.core.model;

import com.fasterxml.jackson.annotation.JsonAlias;

public record GroupMember(
        String id,
        String memberId,
        String username,
        String displayName,
        String type,
        @JsonAlias("createdDate") String createdAt) {
}