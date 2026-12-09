package cn.tolim.brainid.mgt.organization.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record OrganizationCreateRequest(
        @NotBlank @Size(max = 128) String name,
        @NotBlank
        @Pattern(regexp = "[A-Za-z0-9_-]{1,64}", message = "must contain only letters, digits, '_' or '-'")
        String code,
        @Pattern(regexp = "(?i)normal|disabled|inherit", message = "must be normal, disabled or inherit")
        String status,
        Long parentId) {
}