package cn.tolim.brainid.mgpt.authorization;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class ScopePermissionViews {

    private static final String SCOPE_TOKEN_PATTERN = "[\\x21\\x23-\\x5B\\x5D-\\x7E]+";

    private static final String PERMISSION_CODE_PATTERN = "^[a-z][a-z0-9_.:-]{1,199}$";

    private ScopePermissionViews() {
    }

    public record ScopePermissionView(
            String id,
            String appId,
            String scope,
            String resourceId,
            String permissionCode,
            String createdBy,
            Instant createdDate) {
    }

    public record ScopePermissionCreateRequest(
            @NotBlank @Size(max = 45) String appId,
            @NotBlank @Size(max = 100) @Pattern(regexp = SCOPE_TOKEN_PATTERN) String scope,
            @NotBlank @Size(max = 50) String resourceId,
            @NotBlank @Size(max = 200) @Pattern(regexp = PERMISSION_CODE_PATTERN)
            String permissionCode) {
    }

    public record ScopeMappingReplaceRequest(
            @NotBlank @Size(max = 45) String appId,
            @NotBlank @Size(max = 100) @Pattern(regexp = SCOPE_TOKEN_PATTERN) String scope,
            @NotNull @Valid List<ScopeMappingEntry> mappings) {
    }

    public record ScopeMappingEntry(
            @NotBlank @Size(max = 50) String resourceId,
            @NotBlank @Size(max = 200) @Pattern(regexp = PERMISSION_CODE_PATTERN)
            String permissionCode) {
    }
}