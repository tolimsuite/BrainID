package cn.tolim.brainid.authentication.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PasswordResetRequest(
        @NotNull
        PasswordResetChannel channel,
        @NotBlank
        @Size(max = 254)
        String subject,
        @NotBlank
        @Pattern(regexp = "\\d{4,10}", message = "must be a numeric verification code")
        String code,
        @NotBlank
        String newPassword) {
}