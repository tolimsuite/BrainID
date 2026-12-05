package cn.tolim.brainid.platform.sdk.core.model;

import com.fasterxml.jackson.annotation.JsonAlias;

public record Group(
        String id,
        String name,
        String code,
        String category,
        Boolean active,
        Integer status,
        @JsonAlias("createdDate") String createdAt) {
}