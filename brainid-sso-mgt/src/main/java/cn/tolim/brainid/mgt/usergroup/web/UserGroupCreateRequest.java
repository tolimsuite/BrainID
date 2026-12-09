package cn.tolim.brainid.mgt.usergroup.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UserGroupCreateRequest(
        @NotBlank @Size(max = 128) String name,
        @NotBlank
        @Pattern(regexp = "[A-Za-z0-9_-]{1,64}", message = "must contain only letters, digits, '_' or '-'")
        String code,
        @Pattern(regexp = "(?i)normal|disabled", message = "must be normal or disabled")
        String status) {
}