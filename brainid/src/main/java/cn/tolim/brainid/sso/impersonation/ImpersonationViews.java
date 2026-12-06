package cn.tolim.brainid.sso.impersonation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class ImpersonationViews {

    private ImpersonationViews() {
    }

    public record ConsumeRequest(
            @NotBlank @Size(max = 200) String ticket) {
    }

    public record Consumption(
            String token,
            String type,
            int expiresIn,
            String targetUserId,
            String username,
            String displayName,
            String actorId,
            String reason) {
    }
}