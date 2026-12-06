package cn.tolim.brainid.mgpt.authorization;

import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

public final class OrgDomainViews {

    private OrgDomainViews() {
    }

    public record OrgDomainView(
            String id,
            String orgId,
            String domain,
            String createdBy,
            Instant createdDate) {
    }

    public record OrgDomainCreateRequest(
            @NotBlank String orgId,
            @NotBlank String domain) {
    }
}