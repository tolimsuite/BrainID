package cn.tolim.brainid.mgt.tenant.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TenantUpdateRequest(
        @NotBlank @Size(max = 128) String name,
        @NotBlank String status) {
}