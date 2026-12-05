package cn.tolim.brainid.mgpt.authorization;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public final class OrgDomainViews {

    private OrgDomainViews() {
    }

    public record OrgDomainView(
            String id,
            String orgId,
            String domain,
            boolean verified,
            String createdBy,
            Instant createdDate) {
    }

    public record OrgDomainCreateRequest(
            @NotBlank String orgId,
            @NotBlank String domain) {
    }

    public record OrgDomainUpdateRequest(@NotNull Boolean verified) {
    }
}