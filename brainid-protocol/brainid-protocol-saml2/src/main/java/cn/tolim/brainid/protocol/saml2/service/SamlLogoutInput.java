package cn.tolim.brainid.protocol.saml2.service;

import java.util.Objects;

import cn.tolim.brainid.protocol.saml2.binding.SamlBinding;

public record SamlLogoutInput(
        SamlBinding binding,
        String samlRequest,
        String samlResponse,
        String relayState,
        String signature,
        String sigAlg,
        String rawQuery) {

    public SamlLogoutInput {
        Objects.requireNonNull(binding, "binding must not be null");
    }

    public SamlLogoutInput(
            SamlBinding binding,
            String samlRequest,
            String samlResponse,
            String signature,
            String sigAlg,
            String rawQuery) {
        this(binding, samlRequest, samlResponse, null, signature, sigAlg, rawQuery);
    }

    public boolean signed() {
        return signature != null && !signature.isBlank();
    }
}