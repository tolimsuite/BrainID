package cn.tolim.brainid.mgpt.upstream;

import java.time.Instant;

public record UpstreamSamlIdp(
        String id,
        String instId,
        String name,
        String entityId,
        String oauthUrl,
        String sloUrl,
        String signingCert,
        String nameIdFormat,
        SamlAttributeMapping attributeMapping,
        boolean jitEnabled,
        int status,
        String createdBy,
        Instant createdDate) {

    public static final int ENABLED = 1;
}