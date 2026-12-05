package cn.tolim.brainid.openapi.identity;

import jakarta.validation.constraints.Size;

public record OrganizationUpdateRequest(
        @Size(max = 200) String name,
        @Size(max = 45) String code,
        @Size(max = 45) String parentId) {
}