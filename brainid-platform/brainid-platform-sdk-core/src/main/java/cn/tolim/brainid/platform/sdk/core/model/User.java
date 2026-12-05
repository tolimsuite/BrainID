package cn.tolim.brainid.platform.sdk.core.model;

import com.fasterxml.jackson.annotation.JsonAlias;

public record User(
        String id,
        String username,
        String displayName,
        String email,
        String mobile,
        String orgId,
        Boolean active,
        Integer status,
        @JsonAlias("createdDate") String createdAt) {
}