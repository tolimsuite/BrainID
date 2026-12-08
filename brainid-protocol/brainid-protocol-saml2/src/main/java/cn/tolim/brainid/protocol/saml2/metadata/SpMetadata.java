package cn.tolim.brainid.protocol.saml2.metadata;

import java.util.List;

public record SpMetadata(
        String entityId,
        String acsUrl,
        String sloUrl,
        boolean authnRequestsSigned,
        List<String> signingCertificates) {

    public SpMetadata {
        if (entityId == null || entityId.isBlank()) {
            throw new IllegalArgumentException("entityId must not be blank");
        }
        signingCertificates = signingCertificates == null ? List.of() : List.copyOf(signingCertificates);
    }

    public SpMetadata(String entityId, String acsUrl, String sloUrl, boolean authnRequestsSigned) {
        this(entityId, acsUrl, sloUrl, authnRequestsSigned, List.of());
    }

    public SpMetadata(String entityId, String acsUrl, String sloUrl) {
        this(entityId, acsUrl, sloUrl, false, List.of());
    }
}