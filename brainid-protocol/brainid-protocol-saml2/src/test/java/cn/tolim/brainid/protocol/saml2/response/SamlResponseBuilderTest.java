package cn.tolim.brainid.protocol.saml2.response;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlNodes;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlParser;
import cn.tolim.brainid.protocol.saml2.config.SamlProperties;
import cn.tolim.brainid.protocol.saml2.service.SamlClient;
import cn.tolim.brainid.protocol.saml2.signing.SamlSignatureVerifier;
import cn.tolim.brainid.protocol.saml2.signing.SamlSigner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

class SamlResponseBuilderTest {

    private static final String KEY_ID = "saml-response-test";
    private static final String IDP_ENTITY_ID = "https://idp.example.com/saml2/metadata";
    private static final String SP_ENTITY_ID = "https://sp.example.com/metadata";
    private static final String ACS_URL = "https://sp.example.com/acs";
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private CryptoFacade crypto;
    private SamlResponseBuilder builder;
    private SamlSignatureVerifier verifier;

    @BeforeEach
    void setUp() {
        crypto = CryptoFacade.create();
        crypto.signatures().ensureRsaKey(KEY_ID, 2048);
        SamlProperties properties = new SamlProperties(
                IDP_ENTITY_ID,
                URI.create("https://idp.example.com"),
                null,
                null,
                null,
                KEY_ID,
                URI.create("/login"),
                "satoken",
                Duration.ofMinutes(5),
                Duration.ofMinutes(15),
                Duration.ofMinutes(2),
                false);
        SamlSigner signer = new SamlSigner(crypto, KEY_ID);
        builder = new SamlResponseBuilder(properties, crypto, signer, Clock.fixed(NOW, ZoneOffset.UTC));
        verifier = new SamlSignatureVerifier(crypto);
    }

    @AfterEach
    void tearDown() {
        crypto.close();
    }

    @Test
    void buildsASignedAssertionAndSignedResponse() {
        SamlClient client = new SamlClient(42L, SP_ENTITY_ID, ACS_URL, null, null, Map.of());
        ProtocolSubject subject = new ProtocolSubject(7L, "acme", "alice", "Alice Doe");

        String xml = builder.build(client, subject, "_request-1");
        Document document = new SamlXmlParser().parse(xml.getBytes(StandardCharsets.UTF_8));
        Element response = document.getDocumentElement();

        assertThat(verifier.verify(response, KEY_ID)).isTrue();
        String assertionId = response.getAttribute("InResponseTo");
        assertThat(assertionId).isEqualTo("_request-1");
        assertThat(response.getAttribute("Destination")).isEqualTo(ACS_URL);

        Element assertion = childAssertion(response);
        assertThat(verifier.verify(assertion, KEY_ID)).isTrue();
        String assertionXml = xml;
        assertThat(assertionXml)
                .contains("<saml2:Audience>" + SP_ENTITY_ID + "</saml2:Audience>")
                .contains("Recipient=\"" + ACS_URL + "\"")
                .contains("InResponseTo=\"_request-1\"")
                .contains("<saml2:NameID")
                .contains(">7</saml2:NameID>")
                .contains("Name=\"username\"")
                .contains(">alice</saml2:AttributeValue>")
                .contains("Name=\"displayName\"")
                .contains(">Alice Doe</saml2:AttributeValue>");
    }

    @Test
    void rejectsTamperedResponse() {
        SamlClient client = new SamlClient(42L, SP_ENTITY_ID, ACS_URL, null, null, Map.of());
        String xml = builder.build(client, new ProtocolSubject(7L, "acme", "alice", "Alice Doe"), "_request-2");
        Document document = new SamlXmlParser().parse(xml.getBytes(StandardCharsets.UTF_8));
        Element response = document.getDocumentElement();
        response.setAttribute("Destination", "https://attacker.example/acs");

        assertThat(verifier.verify(response, KEY_ID)).isFalse();
    }

    private static Element childAssertion(Element response) {
        return SamlXmlNodes.children(
                        response, "urn:oasis:names:tc:SAML:2.0:assertion", "Assertion")
                .getFirst();
    }
}