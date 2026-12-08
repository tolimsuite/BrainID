package cn.tolim.brainid.authentication.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record SmsCodeRequest(
        @NotBlank
        @Pattern(regexp = "\\+?[0-9]{6,20}", message = "must be a valid phone number")
        String phone) {
}