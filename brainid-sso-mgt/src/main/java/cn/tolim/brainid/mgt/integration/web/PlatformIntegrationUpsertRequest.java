package cn.tolim.brainid.mgt.integration.web;

import java.util.Map;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PlatformIntegrationUpsertRequest(
        @NotBlank @Size(max = 128) String appId,
        @Size(max = 256) String secret,
        @Size(max = 128) String corpId,
        @Size(max = 128) String agentId,
        Map<String, Object> config,
        boolean enabled) {
}