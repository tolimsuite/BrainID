package cn.tolim.brainid.mgt.application.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ApplicationStatusRequest(
        @NotBlank
        @Pattern(regexp = "(?i)active|disabled", message = "must be active or disabled")
        String status) {
}