package cn.tolim.brainid.protocol.saml2.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.Map;

import cn.tolim.brainid.protocol.saml2.InMemoryProtocolClientConfigRepository;
import cn.tolim.brainid.protocol.saml2.SamlTestCertificates;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlParser;
import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlResponderException;
import cn.tolim.brainid.protocol.saml2.metadata.SpMetadataParser;
import org.junit.jupiter.api.Test;

class StoredSamlClientDirectoryTest {

    private static final String ENTITY_ID = "https://sp.example.com/metadata";
    private static final String ACS_URL = "https://sp.example.com/acs";
    private static final String SLO_URL = "https://sp.example.com/slo";

    private final InMemoryProtocolClientConfigRepository configs = new InMemoryProtocolClientConfigRepository();
    private final SpMetadataParser metadataParser = new SpMetadataParser(new SamlXmlParser());
    private final SamlClientDirectory directory = new StoredSamlClientDirectory(configs, metadataParser);

    @Test
    void resolvesTheConfiguredVerificationKeyAndSigningRequirement() {
        configs.register(InMemoryProtocolClientConfigRepository.config(
                42L,
                ENTITY_ID,
                ACS_URL,
                SLO_URL,
                null,
                Map.of(
                        SamlClient.VERIFY_KEY_ID_ATTRIBUTE, "sp-signing-key",
                        SamlClient.REQUIRE_SIGNED_REQUEST_ATTRIBUTE, "true")));

        SamlClient client = directory.findByEntityId(ENTITY_ID).orElseThrow();

        assertThat(client.verifyKeyId()).isEqualTo("sp-signing-key");
        assertThat(client.requireSignedRequest()).isTrue();
    }

    @Test
    void treatsRequestsAsUnsignedByDefault() {
        configs.register(InMemoryProtocolClientConfigRepository.config(
                42L, ENTITY_ID, ACS_URL, SLO_URL, null, Map.of()));

        assertThat(directory.findByEntityId(ENTITY_ID).orElseThrow().requireSignedRequest()).isFalse();
        assertThat(directory.findByEntityId(ENTITY_ID).orElseThrow().verifyKeyId()).isNull();
    }

    @Test
    void honoursTheSigningRequirementDeclaredInMetadata() {
        String metadata = "<md:EntityDescriptor xmlns:md=\"urn:oasis:names:tc:SAML:2.0:metadata\" entityID=\""
                + ENTITY_ID + "\"><md:SPSSODescriptor"
                + " protocolSupportEnumeration=\"urn:oasis:names:tc:SAML:2.0:protocol\" AuthnRequestsSigned=\"true\">"
                + "<md:AssertionConsumerService Binding=\"urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST\""
                + " Location=\"" + ACS_URL + "\" index=\"0\"/>"
                + "<md:SingleLogoutService Binding=\"urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect\""
                + " Location=\"" + SLO_URL + "\"/>"
                + "</md:SPSSODescriptor></md:EntityDescriptor>";
        configs.register(InMemoryProtocolClientConfigRepository.config(
                42L, null, null, null, metadata, Map.of()));

        SamlClient client = directory.findByEntityId(ENTITY_ID).orElseThrow();

        assertThat(client.entityId()).isEqualTo(ENTITY_ID);
        assertThat(client.acsUrl()).isEqualTo(ACS_URL);
        assertThat(client.sloUrl()).isEqualTo(SLO_URL);
        assertThat(client.requireSignedRequest()).isTrue();
    }

    @Test
    void exposesTheSigningCertificateDeclaredInMetadata() {
        String metadata = "<md:EntityDescriptor xmlns:md=\"urn:oasis:names:tc:SAML:2.0:metadata\" entityID=\""
                + ENTITY_ID + "\"><md:SPSSODescriptor"
                + " protocolSupportEnumeration=\"urn:oasis:names:tc:SAML:2.0:protocol\" AuthnRequestsSigned=\"true\">"
                + "<md:KeyDescriptor use=\"signing\"><ds:KeyInfo xmlns:ds=\"http://www.w3.org/2000/09/xmldsig#\">"
                + "<ds:X509Data><ds:X509Certificate>" + SamlTestCertificates.SP_SIGNING_CERTIFICATE
                + "</ds:X509Certificate></ds:X509Data></ds:KeyInfo></md:KeyDescriptor>"
                + "<md:AssertionConsumerService Binding=\"urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST\""
                + " Location=\"" + ACS_URL + "\" index=\"0\"/>"
                + "</md:SPSSODescriptor></md:EntityDescriptor>";
        configs.register(InMemoryProtocolClientConfigRepository.config(
                42L, null, null, null, metadata, Map.of()));

        SamlClient client = directory.findByEntityId(ENTITY_ID).orElseThrow();

        assertThat(client.requireSignedRequest()).isTrue();
        assertThat(client.verifyCertificates()).containsExactly(SamlTestCertificates.SP_SIGNING_CERTIFICATE);
    }

    @Test
    void rejectsAnUnexpressedSigningRequirementAttribute() {
        configs.register(InMemoryProtocolClientConfigRepository.config(
                42L, ENTITY_ID, ACS_URL, SLO_URL, null,
                Map.of(SamlClient.REQUIRE_SIGNED_REQUEST_ATTRIBUTE, "yes")));

        assertThatExceptionOfType(SamlResponderException.class)
                .isThrownBy(() -> directory.findByEntityId(ENTITY_ID))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.CLIENT_MISCONFIGURED));
    }

    @Test
    void ignoresClientsOfOtherProtocols() {
        assertThat(directory.findByEntityId(ENTITY_ID)).isEmpty();
    }
}