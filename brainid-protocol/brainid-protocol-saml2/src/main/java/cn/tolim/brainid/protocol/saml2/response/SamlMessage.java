package cn.tolim.brainid.protocol.saml2.response;

import java.util.Objects;

public record SamlMessage(String id, String xml) {

    public SamlMessage {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        Objects.requireNonNull(xml, "xml must not be null");
    }
}