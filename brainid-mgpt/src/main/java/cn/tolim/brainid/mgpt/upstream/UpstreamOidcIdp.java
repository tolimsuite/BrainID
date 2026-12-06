package cn.tolim.brainid.mgpt.upstream;

import java.time.Instant;

public record UpstreamOidcIdp(
        String id,
        String instId,
        String name,
        String issuer,
        String clientId,
        String clientSecretCiphertext,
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