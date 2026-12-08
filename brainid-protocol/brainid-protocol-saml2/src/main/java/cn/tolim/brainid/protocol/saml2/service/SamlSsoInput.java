package cn.tolim.brainid.protocol.saml2.service;

import java.util.Objects;

import cn.tolim.brainid.protocol.saml2.binding.SamlBinding;

public record SamlSsoInput(
        SamlBinding binding,
        String samlRequest,
        String relayState,
        String signature,
        String sigAlg,
        String confirmedRequestId,
        String rawQuery) {

    public SamlSsoInput {
        Objects.requireNonNull(binding, "binding must not be null");
    }

    public boolean signed() {
        return signature != null && !signature.isBlank();
    }
}