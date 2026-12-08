package cn.tolim.brainid.mgt.tenant.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TenantDataSourceUpsertRequest(
        @NotBlank @Size(max = 255) String host,
        @NotNull @Min(1) @Max(65535) Integer port,
        @NotBlank @Size(max = 128) String databaseName,
        @Size(max = 128) String schemaName,
        @NotBlank @Size(max = 128) String username,
        @Size(max = 256) String password,
        @NotBlank @Size(max = 32) String sslMode,
        @Min(1) @Max(50) int poolMax,
        @Min(0) @Max(50) int poolMin,
        @Min(1000) @Max(60000) int connectTimeoutMs) {
}