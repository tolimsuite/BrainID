package cn.tolim.brainid.openapi.identity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OrganizationCreateRequest(
        @NotBlank @Size(max = 200) String name,
        @Size(max = 45) String code,
        @Size(max = 45) String parentId) {
}