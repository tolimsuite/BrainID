package cn.tolim.brainid.protocol.saml2.request;

import java.time.Instant;
import java.util.Objects;

import org.w3c.dom.Document;

public record SamlLogoutRequest(
        String id,
        String issuer,
        String destination,
        Instant issueInstant,
        Instant notOnOrAfter,
        boolean signed,
        Document document) {

    public SamlLogoutRequest {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException("issuer must not be blank");
        }
        Objects.requireNonNull(document, "document must not be null");
    }

    public SamlLogoutRequest(
            String id,
            String issuer,
            String destination,
            Instant notOnOrAfter,
            boolean signed,
            Document document) {
        this(id, issuer, destination, null, notOnOrAfter, signed, document);
    }
}