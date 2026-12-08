package cn.tolim.brainid.mgt.tenant.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TenantMemberAddRequest(
        @NotBlank @Size(max = 64) String loginName) {
}