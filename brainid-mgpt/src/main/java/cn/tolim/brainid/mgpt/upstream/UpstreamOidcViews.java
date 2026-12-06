package cn.tolim.brainid.mgpt.upstream;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class UpstreamOidcViews {

    private static final String HTTP_URL = "^https?://\\S+$";

    private UpstreamOidcViews() {
    }

    public record IdpView(
            String id,
            String name,
            String issuer,
            String clientId,
            String scopes,
            String authorizationEndpoint,
            String tokenEndpoint,
            String userinfoEndpoint,
            String jwksUri,
            String attributeMapping,
            boolean jitEnabled,
            int status,
            String createdBy,
            Instant createdDate) {
    }

    public record IdpPage(
            int page,
            int size,
            long total,
            List<IdpView> rows) {
    }

    public record IdpRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 512) @Pattern(regexp = HTTP_URL) String issuer,
            @NotBlank @Size(max = 255) String clientId,
            @Size(max = 1024) String clientSecret,
            @Size(max = 500) String scopes,
            @Size(max = 1024) @Pattern(regexp = HTTP_URL) String authorizationEndpoint,
            @Size(max = 1024) @Pattern(regexp = HTTP_URL) String tokenEndpoint,
            @Size(max = 1024) @Pattern(regexp = HTTP_URL) String userinfoEndpoint,
            @Size(max = 1024) @Pattern(regexp = HTTP_URL) String jwksUri,
            @Size(max = 4000) String attributeMapping,
            Boolean jitEnabled,
            @Min(1) @Max(2) Integer status) {
    }

    public record DiscoveryRequest(
            @NotBlank @Size(max = 512) @Pattern(regexp = HTTP_URL) String issuer) {
    }

    public record DiscoveryResult(
            String authorizationEndpoint,
            String tokenEndpoint,
            String userinfoEndpoint,
            String jwksUri) {
    }
}