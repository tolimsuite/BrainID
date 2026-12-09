package cn.tolim.brainid.authentication.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PasswordLoginRequest(
        @NotBlank
        @Pattern(regexp = "(?i)[a-z0-9][a-z0-9._@-]{2,63}", message = "must be a valid login name")
        String loginName,
        @NotBlank String password) {
}