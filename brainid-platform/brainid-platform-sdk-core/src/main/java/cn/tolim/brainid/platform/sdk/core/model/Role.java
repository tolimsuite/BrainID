package cn.tolim.brainid.platform.sdk.core.model;

import com.fasterxml.jackson.annotation.JsonAlias;

public record Role(
        String id,
        String code,
        String name,
        String category,
        String appId,
        Boolean active,
        Integer status,
        String description,
        @JsonAlias("createdDate") String createdAt) {
}