package cn.tolim.brainid.protocol.saml2.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import cn.tolim.brainid.protocol.saml2.SamlTestRequests;
import cn.tolim.brainid.protocol.saml2.binding.PostBinding;
import cn.tolim.brainid.protocol.saml2.binding.RedirectBinding;
import cn.tolim.brainid.protocol.saml2.binding.SamlBinding;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlParser;
import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlRequestException;
import cn.tolim.brainid.protocol.saml2.error.SamlStatus;
import org.junit.jupiter.api.Test;
import org.opensaml.saml.common.SAMLVersion;
import org.opensaml.saml.saml2.core.AuthnRequest;
import org.opensaml.saml.saml2.core.NameIDPolicy;
import org.w3c.dom.Document;

class SamlAuthnRequestParserTest {

    private static final String SP_ENTITY_ID = "https://sp.example.com/metadata";
    private static final String ACS_URL = "https://sp.example.com/acs";
    private static final String SSO_URL = "https://idp.example.com/apis/brainid.tolim.cn/0.1.0-alpha.1/saml2/sso";
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final String UNSPECIFIED_NAME_ID_FORMAT = "urn:oasis:names:tc:SAML:2.0:nameid-format:unspecified";

    private final SamlAuthnRequestParser parser = new SamlAuthnRequestParser(new SamlXmlParser());

    @Test
    void readsTheAuthenticationRequestFields() {
        AuthnRequest request = SamlTestRequests.authnRequest("_request-1", SP_ENTITY_ID, NOW);
        request.setDestination(SSO_URL);
        request.setAssertionConsumerServiceURL(ACS_URL);
        request.setProtocolBinding(SamlBinding.HTTP_POST.uri());
        request.setNameIDPolicy(nameIdPolicy(UNSPECIFIED_NAME_ID_FORMAT));
        Document document = SamlTestRequests.document(request);

        SamlAuthnRequest parsed = parser.parse(SamlBinding.HTTP_POST, SamlTestRequests.post(document));

        assertThat(parsed.id()).isEqualTo("_request-1");
        assertThat(parsed.issuer()).isEqualTo(SP_ENTITY_ID);
        assertThat(parsed.destination()).isEqualTo(SSO_URL);
        assertThat(parsed.assertionConsumerServiceUrl()).isEqualTo(ACS_URL);
        assertThat(parsed.protocolBinding()).isEqualTo(SamlBinding.HTTP_POST.uri());
        assertThat(parsed.nameIdFormat()).isEqualTo(UNSPECIFIED_NAME_ID_FORMAT);
        assertThat(parsed.issueInstant()).isEqualTo(NOW);
        assertThat(parsed.signed()).isFalse();
        assertThat(parsed.passive()).isFalse();
        assertThat(parsed.forceAuthn()).isFalse();
    }

    @Test
    void readsARedirectBindingRequest() {
        Document document = SamlTestRequests.document(
                SamlTestRequests.authnRequest("_request-2", SP_ENTITY_ID, NOW));

        SamlAuthnRequest parsed = parser.parse(SamlBinding.HTTP_REDIRECT, SamlTestRequests.redirect(document));

        assertThat(parsed.id()).isEqualTo("_request-2");
    }

    @Test
    void rejectsAMessageThatIsNotAnAuthnRequest() {
        Document document = SamlTestRequests.document(
                SamlTestRequests.logoutRequest("_request-3", SP_ENTITY_ID, NOW));

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> parser.parse(SamlBinding.HTTP_POST, SamlTestRequests.post(document)))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.REQUEST_INVALID));
    }

    @Test
    void rejectsAnUnsupportedProtocolVersion() {
        AuthnRequest request = SamlTestRequests.authnRequest("_request-4", SP_ENTITY_ID, NOW);
        request.setVersion(SAMLVersion.VERSION_11);

        Document document = SamlTestRequests.document(request);

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> parser.parse(SamlBinding.HTTP_POST, SamlTestRequests.post(document)))
                .satisfies(exception -> assertThat(exception.statusCode()).isEqualTo(SamlStatus.VERSION_MISMATCH));
    }

    @Test
    void rejectsARequestWithoutAnIssuer() {
        AuthnRequest request = SamlTestRequests.authnRequest("_request-5", SP_ENTITY_ID, NOW);
        request.setIssuer(null);

        Document document = SamlTestRequests.document(request);

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> parser.parse(SamlBinding.HTTP_POST, SamlTestRequests.post(document)))
                .withMessageContaining("Issuer");
    }

    @Test
    void rejectsADocumentTypeDeclarationInsideARequest() {
        String xml = "<!DOCTYPE samlp:AuthnRequest [<!ENTITY payload \"injected\">]>"
                + "<samlp:AuthnRequest xmlns:samlp=\"urn:oasis:names:tc:SAML:2.0:protocol\""
                + " ID=\"_request-6\" Version=\"2.0\" IssueInstant=\"" + NOW + "\">"
                + "<saml:Issuer xmlns:saml=\"urn:oasis:names:tc:SAML:2.0:assertion\">&payload;</saml:Issuer>"
                + "</samlp:AuthnRequest>";

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> parser.parse(
                        SamlBinding.HTTP_POST, PostBinding.encode(xml.getBytes(StandardCharsets.UTF_8))))
                .withMessageContaining("not well-formed XML");
    }

    @Test
    void rejectsAPayloadThatIsNotBase64() {
        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> parser.parse(SamlBinding.HTTP_POST, "%%%"))
                .withMessageContaining("base64");
    }

    @Test
    void rejectsADeflatedPayloadThatIsNotAnAuthenticationRequest() {
        String xml = "<samlp:Response xmlns:samlp=\"urn:oasis:names:tc:SAML:2.0:protocol\""
                + " ID=\"_response-1\" Version=\"2.0\" IssueInstant=\"" + NOW + "\"/>";

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> parser.parse(
                        SamlBinding.HTTP_REDIRECT,
                        RedirectBinding.encode(xml.getBytes(StandardCharsets.UTF_8))))
                .withMessageContaining("AuthnRequest");
    }

    private static NameIDPolicy nameIdPolicy(String format) {
        NameIDPolicy policy = SamlTestRequests.newObject(NameIDPolicy.DEFAULT_ELEMENT_NAME);
        policy.setFormat(format);
        return policy;
    }
}