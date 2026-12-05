package cn.tolim.brainid.openapi.identity;

import jakarta.validation.constraints.NotBlank;

import java.util.Map;

public record PolicyEnforceRequest(
        @NotBlank String sub,
        @NotBlank String dom,
        @NotBlank String obj,
        @NotBlank String act,
        Map<String, Object> context) {
}