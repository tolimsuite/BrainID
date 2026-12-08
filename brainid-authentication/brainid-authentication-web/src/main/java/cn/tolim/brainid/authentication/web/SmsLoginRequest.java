package cn.tolim.brainid.authentication.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record SmsLoginRequest(
        @NotBlank
        @Pattern(regexp = "\\+?[0-9]{6,20}", message = "must be a valid phone number")
        String phone,
        @NotBlank
        @Pattern(regexp = "\\d{4,10}", message = "must be a numeric verification code")
        String code) {
}