package cn.tolim.brainid.protocol.saml2.service;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import cn.tolim.brainid.protocol.saml2.binding.PostBinding;
import cn.tolim.brainid.protocol.saml2.binding.RedirectBinding;
import cn.tolim.brainid.protocol.saml2.binding.SamlBinding;
import cn.tolim.brainid.protocol.saml2.response.SamlHtmlForm;
import cn.tolim.brainid.protocol.saml2.response.SamlResult;

final class SamlMessageDelivery {

    static SamlResult deliver(SamlBinding binding, URI target, String xml, String relayState) {
        Objects.requireNonNull(target, "target must not be null");
        byte[] message = xml.getBytes(StandardCharsets.UTF_8);
        return switch (binding) {
            case HTTP_REDIRECT -> new SamlResult.Redirect(URI.create(target
                    + (target.getRawQuery() == null || target.getRawQuery().isEmpty() ? "?" : "&")
                    + "SAMLResponse=" + URLEncoder.encode(RedirectBinding.encode(message), StandardCharsets.UTF_8)
                    + relayState(relayState)));
            case HTTP_POST -> new SamlResult.PostForm(
                    SamlHtmlForm.post(target, PostBinding.encode(message), relayState));
        };
    }

    private static String relayState(String relayState) {
        return relayState == null
                ? ""
                : "&RelayState=" + URLEncoder.encode(relayState, StandardCharsets.UTF_8);
    }

    private SamlMessageDelivery() {
    }
}