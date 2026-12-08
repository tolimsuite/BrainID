package cn.tolim.brainid.authentication.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PasswordResetCodeRequest(
        @NotNull
        PasswordResetChannel channel,
        @NotBlank
        @Size(max = 254)
        String subject) {
}