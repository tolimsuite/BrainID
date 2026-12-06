package cn.tolim.brainid.sso.uc;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class UcAppPasswordViews {

    private UcAppPasswordViews() {
    }

    public record AppPasswordStatus(boolean configured, List<String> protectedApps) {
        public AppPasswordStatus {
            protectedApps = protectedApps == null ? List.of() : List.copyOf(protectedApps);
        }
    }

    public record SetRequest(
            @NotBlank @Size(max = 128) String oldPassword,
            @NotBlank @Size(min = 6, max = 128) String newPassword,
            @NotBlank @Size(max = 128) String confirmPassword) {
    }

    public record ProtectedAppsRequest(
            @NotNull @Size(max = 100) List<@Valid @NotBlank @Size(max = 45) String> appIds) {
        public ProtectedAppsRequest {
            appIds = appIds == null ? List.of() : List.copyOf(appIds);
        }
    }
}