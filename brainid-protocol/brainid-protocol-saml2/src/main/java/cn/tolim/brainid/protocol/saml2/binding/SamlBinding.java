package cn.tolim.brainid.protocol.saml2.binding;

import java.util.Optional;

import org.opensaml.saml.common.xml.SAMLConstants;

public enum SamlBinding {

    HTTP_REDIRECT(SAMLConstants.SAML2_REDIRECT_BINDING_URI),
    HTTP_POST(SAMLConstants.SAML2_POST_BINDING_URI);

    private final String uri;

    SamlBinding(String uri) {
        this.uri = uri;
    }

    public String uri() {
        return uri;
    }

    public static Optional<SamlBinding> fromUri(String uri) {
        for (SamlBinding binding : values()) {
            if (binding.uri.equals(uri)) {
                return Optional.of(binding);
            }
        }
        return Optional.empty();
    }
}