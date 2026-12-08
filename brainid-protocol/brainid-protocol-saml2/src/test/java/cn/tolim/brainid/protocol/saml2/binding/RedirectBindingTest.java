package cn.tolim.brainid.protocol.saml2.binding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.nio.charset.StandardCharsets;

import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlRequestException;
import org.junit.jupiter.api.Test;

class RedirectBindingTest {

    @Test
    void roundTripsADeflatedMessage() {
        byte[] xml = "<samlp:AuthnRequest xmlns:samlp=\"urn:oasis:names:tc:SAML:2.0:protocol\"/>"
                .getBytes(StandardCharsets.UTF_8);

        byte[] decoded = RedirectBinding.decode(RedirectBinding.encode(xml));

        assertThat(new String(decoded, StandardCharsets.UTF_8)).isEqualTo(new String(xml, StandardCharsets.UTF_8));
    }

    @Test
    void rejectsValueThatIsNotBase64() {
        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> RedirectBinding.decode("not-base64-%%%"))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.REQUEST_INVALID));
    }

    @Test
    void rejectsValueThatIsNotDeflatedData() {
        String notDeflated = java.util.Base64.getEncoder().encodeToString("plain xml".getBytes(StandardCharsets.UTF_8));

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> RedirectBinding.decode(notDeflated))
                .withMessageContaining("deflate");
    }

    @Test
    void rejectsPayloadThatInflatesBeyondTheSizeLimit() {
        byte[] oversized = new byte[RedirectBinding.MAX_XML_BYTES + 1];

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> RedirectBinding.decode(RedirectBinding.encode(oversized)))
                .withMessageContaining("maximum decoded size");
    }

    @Test
    void removesTheSignatureParameterFromTheSignedContent() {
        String rawQuery = "SAMLRequest=abc%2Fdef&RelayState=state&SigAlg=http%3A%2F%2Fwww.w3.org%2F2001%2F04"
                + "%2Fxmldsig-more%23rsa-sha256&Signature=Zm9v";

        assertThat(RedirectBinding.signedContent(rawQuery))
                .isEqualTo("SAMLRequest=abc%2Fdef&RelayState=state&SigAlg=http%3A%2F%2Fwww.w3.org%2F2001%2F04"
                        + "%2Fxmldsig-more%23rsa-sha256");
    }

    @Test
    void keepsTheSignedContentWhenTheSignatureParameterIsFirst() {
        String rawQuery = "Signature=Zm9v&SAMLRequest=abc&RelayState=state&SigAlg=alg";

        assertThat(RedirectBinding.signedContent(rawQuery)).isEqualTo("SAMLRequest=abc&RelayState=state&SigAlg=alg");
    }
}