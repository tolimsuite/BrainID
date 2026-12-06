package cn.tolim.brainid.mgpt.upstream;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class UpstreamViews {

    private UpstreamViews() {
    }

    public record UpstreamSamlIdpView(
            String id,
            String name,
            String entityId,
            String oauthUrl,
            String sloUrl,
            String signingCert,
            String nameIdFormat,
            SamlAttributeMapping attributeMapping,
            int jitEnabled,
            int status,
            String createdBy,
            Instant createdDate) {
    }

    public record UpstreamSamlIdpRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 255) String entityId,
            @NotBlank @Size(max = 1024) String oauthUrl,
            @Size(max = 1024) String sloUrl,
            @NotBlank @Size(max = 20000) String signingCert,
            @NotBlank @Size(max = 255) String nameIdFormat,
            @NotNull @Valid SamlAttributeMapping attributeMapping,
            @NotNull @Min(0) @Max(1) Integer jitEnabled,
            @Min(0) @Max(1) Integer status) {
    }
}