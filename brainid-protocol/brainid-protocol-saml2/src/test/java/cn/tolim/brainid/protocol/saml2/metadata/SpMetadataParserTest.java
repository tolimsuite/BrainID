package cn.tolim.brainid.protocol.saml2.metadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import cn.tolim.brainid.protocol.saml2.SamlTestCertificates;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlParser;
import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlResponderException;
import org.junit.jupiter.api.Test;

class SpMetadataParserTest {

    private static final String ENTITY_ID = "https://sp.example.com/metadata";
    private static final String CERTIFICATE = SamlTestCertificates.SP_SIGNING_CERTIFICATE;

    private final SpMetadataParser parser = new SpMetadataParser(new SamlXmlParser());

    @Test
    void readsTheSigningRequirementAndEndpointsFromMetadata() {
        SpMetadata metadata = parser.parse(metadata(ENTITY_ID, "true"));

        assertThat(metadata.entityId()).isEqualTo(ENTITY_ID);
        assertThat(metadata.acsUrl()).isEqualTo("https://sp.example.com/acs");
        assertThat(metadata.sloUrl()).isEqualTo("https://sp.example.com/slo");
        assertThat(metadata.authnRequestsSigned()).isTrue();
    }

    @Test
    void defaultsToUnsignedRequestsWhenMetadataDoesNotSaySo() {
        assertThat(parser.parse(metadata(ENTITY_ID, null)).authnRequestsSigned()).isFalse();
    }

    @Test
    void prefersThePostBindingForTheAssertionConsumerService() {
        String xml = "<md:EntityDescriptor xmlns:md=\"urn:oasis:names:tc:SAML:2.0:metadata\" entityID=\"" + ENTITY_ID
                + "\"><md:SPSSODescriptor protocolSupportEnumeration=\"urn:oasis:names:tc:SAML:2.0:protocol\">"
                + "<md:AssertionConsumerService Binding=\"urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Artifact\""
                + " Location=\"https://sp.example.com/artifact\" index=\"0\"/>"
                + "<md:AssertionConsumerService Binding=\"urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST\""
                + " Location=\"https://sp.example.com/acs\" index=\"1\"/>"
                + "</md:SPSSODescriptor></md:EntityDescriptor>";

        assertThat(parser.parse(xml).acsUrl()).isEqualTo("https://sp.example.com/acs");
    }

    @Test
    void readsTheSigningCertificateFromMetadata() {
        assertThat(parser.parse(metadataWithKey("signing")).signingCertificates())
                .containsExactly(CERTIFICATE);
    }

    @Test
    void ignoresEncryptionCertificates() {
        assertThat(parser.parse(metadataWithKey("encryption")).signingCertificates()).isEmpty();
    }

    @Test
    void rejectsBlankMetadata() {
        assertThatExceptionOfType(SamlResponderException.class)
                .isThrownBy(() -> parser.parse(" "))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.CLIENT_MISCONFIGURED));
    }

    @Test
    void rejectsMetadataWithoutAnSpDescriptor() {
        String xml = "<md:EntityDescriptor xmlns:md=\"urn:oasis:names:tc:SAML:2.0:metadata\" entityID=\""
                + ENTITY_ID + "\"/>";

        assertThatExceptionOfType(SamlResponderException.class)
                .isThrownBy(() -> parser.parse(xml))
                .withMessageContaining("SPSSODescriptor");
    }

    @Test
    void rejectsAnAssertionConsumerServiceThatIsNotAbsoluteHttp() {
        String xml = metadata(ENTITY_ID, "false").replace("https://sp.example.com/acs", "/acs");

        assertThatExceptionOfType(SamlResponderException.class)
                .isThrownBy(() -> parser.parse(xml))
                .withMessageContaining("absolute http(s) URL");
    }

    private static String metadataWithKey(String use) {
        return "<md:EntityDescriptor xmlns:md=\"urn:oasis:names:tc:SAML:2.0:metadata\" entityID=\"" + ENTITY_ID + "\">"
                + "<md:SPSSODescriptor protocolSupportEnumeration=\"urn:oasis:names:tc:SAML:2.0:protocol\">"
                + "<md:KeyDescriptor use=\"" + use + "\">"
                + "<ds:KeyInfo xmlns:ds=\"http://www.w3.org/2000/09/xmldsig#\"><ds:X509Data>"
                + "<ds:X509Certificate>" + CERTIFICATE + "</ds:X509Certificate>"
                + "</ds:X509Data></ds:KeyInfo></md:KeyDescriptor>"
                + "<md:AssertionConsumerService Binding=\"urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST\""
                + " Location=\"https://sp.example.com/acs\" index=\"0\"/>"
                + "</md:SPSSODescriptor></md:EntityDescriptor>";
    }

    private static String metadata(String entityId, String authnRequestsSigned) {
        String signedAttribute = authnRequestsSigned == null ? "" : " AuthnRequestsSigned=\"" + authnRequestsSigned + "\"";
        return "<md:EntityDescriptor xmlns:md=\"urn:oasis:names:tc:SAML:2.0:metadata\" entityID=\"" + entityId + "\">"
                + "<md:SPSSODescriptor protocolSupportEnumeration=\"urn:oasis:names:tc:SAML:2.0:protocol\""
                + signedAttribute + ">"
                + "<md:AssertionConsumerService Binding=\"urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST\""
                + " Location=\"https://sp.example.com/acs\" index=\"0\"/>"
                + "<md:SingleLogoutService Binding=\"urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect\""
                + " Location=\"https://sp.example.com/slo\"/>"
                + "</md:SPSSODescriptor></md:EntityDescriptor>";
    }
}