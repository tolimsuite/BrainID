package cn.tolim.brainid.platform.sdk.core.model;

import com.fasterxml.jackson.annotation.JsonAlias;

public record Organization(
        String id,
        String name,
        String code,
        String parentId,
        String codePath,
        String namePath,
        Integer level,
        Boolean active,
        Integer status,
        @JsonAlias("createdDate") String createdAt) {
}