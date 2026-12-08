package cn.tolim.brainid.protocol.saml2.request;

import java.time.Instant;
import java.util.Objects;

import org.w3c.dom.Document;

public record SamlAuthnRequest(
        String id,
        String issuer,
        String destination,
        String assertionConsumerServiceUrl,
        String protocolBinding,
        String nameIdFormat,
        Instant issueInstant,
        boolean passive,
        boolean forceAuthn,
        boolean signed,
        Document document) {

    public SamlAuthnRequest {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException("issuer must not be blank");
        }
        Objects.requireNonNull(issueInstant, "issueInstant must not be null");
    }

    public SamlAuthnRequest(
            String id,
            String issuer,
            String destination,
            String protocolBinding,
            String nameIdFormat,
            Instant issueInstant,
            boolean passive,
            boolean forceAuthn,
            boolean signed,
            Document document) {
        this(id, issuer, destination, null, protocolBinding, nameIdFormat, issueInstant, passive, forceAuthn,
                signed, document);
    }
}