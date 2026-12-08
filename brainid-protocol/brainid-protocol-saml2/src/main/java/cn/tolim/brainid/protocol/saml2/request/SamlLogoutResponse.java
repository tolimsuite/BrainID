package cn.tolim.brainid.protocol.saml2.request;

import java.util.Objects;

import org.w3c.dom.Document;

public record SamlLogoutResponse(
        String id,
        String issuer,
        String destination,
        String inResponseTo,
        String statusCode,
        boolean signed,
        Document document) {

    public SamlLogoutResponse {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException("issuer must not be blank");
        }
        Objects.requireNonNull(document, "document must not be null");
    }
}