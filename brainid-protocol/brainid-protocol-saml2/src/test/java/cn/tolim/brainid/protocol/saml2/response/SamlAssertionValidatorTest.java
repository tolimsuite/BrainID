package cn.tolim.brainid.protocol.saml2.response;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlParser;
import cn.tolim.brainid.protocol.saml2.config.SamlProperties;
import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlResponderException;
import cn.tolim.brainid.protocol.saml2.service.SamlClient;
import cn.tolim.brainid.protocol.saml2.signing.SamlSigner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

class SamlAssertionValidatorTest {

    private static final String KEY_ID = "saml-assertion-test";
    private static final String IDP_ENTITY_ID = "https://idp.example.com/saml2/metadata";
    private static final String SP_ENTITY_ID = "https://sp.example.com/metadata";
    private static final String ACS_URL = "https://sp.example.com/acs";
    private static final String ASSERTION_NAMESPACE = "urn:oasis:names:tc:SAML:2.0:assertion";
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final ProtocolSubject ALICE = new ProtocolSubject(7L, "acme", "alice", "Alice Doe");

    private CryptoFacade crypto;
    private SamlResponseBuilder builder;

    @BeforeEach
    void setUp() {
        crypto = CryptoFacade.create();
        crypto.signatures().ensureRsaKey(KEY_ID, 2048);
        SamlProperties properties = properties(Duration.ofMinutes(5), Duration.ofMinutes(2));
        builder = new SamlResponseBuilder(
                properties, crypto, new SamlSigner(crypto, KEY_ID), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @AfterEach
    void tearDown() {
        crypto.close();
    }

    @Test
    void acceptsTheResponseTheIdpProduces() {
        Element response = response();

        assertThatCode(() -> SamlAssertionValidator.requireValidContract(response, expectation(NOW)))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsAChangedAudience() {
        Element response = response();
        audience(response).setTextContent("https://attacker.example/metadata");

        assertThatExceptionOfType(SamlResponderException.class)
                .isThrownBy(() -> SamlAssertionValidator.requireValidContract(response, expectation(NOW)))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.RESPONSE_INVALID))
                .withMessageContaining("audience");
    }

    @Test
    void rejectsAChangedRecipient() {
        Element response = response();
        confirmationData(response).setAttribute("Recipient", "https://attacker.example/acs");

        assertThatExceptionOfType(SamlResponderException.class)
                .isThrownBy(() -> SamlAssertionValidator.requireValidContract(response, expectation(NOW)))
                .withMessageContaining("Recipient");
    }

    @Test
    void rejectsAChangedInResponseTo() {
        Element response = response();
        response.setAttribute("InResponseTo", "_other");

        assertThatExceptionOfType(SamlResponderException.class)
                .isThrownBy(() -> SamlAssertionValidator.requireValidContract(response, expectation(NOW)))
                .withMessageContaining("InResponseTo");
    }

    @Test
    void rejectsAnExpiredSubjectConfirmation() {
        Element response = response();
        confirmationData(response).setAttribute("NotOnOrAfter", NOW.minusSeconds(1).toString());

        assertThatExceptionOfType(SamlResponderException.class)
                .isThrownBy(() -> SamlAssertionValidator.requireValidContract(response, expectation(NOW)))
                .withMessageContaining("subject confirmation");
    }

    @Test
    void rejectsConditionsThatStartBeyondTheClockSkew() {
        Element response = response();
        conditions(response).setAttribute("NotBefore", NOW.plus(Duration.ofMinutes(5)).toString());

        assertThatExceptionOfType(SamlResponderException.class)
                .isThrownBy(() -> SamlAssertionValidator.requireValidContract(response, expectation(NOW)))
                .withMessageContaining("clock skew");
    }

    @Test
    void acceptsConditionsThatStartWithinTheClockSkew() {
        Element response = response();
        conditions(response).setAttribute("NotBefore", NOW.plus(Duration.ofMinutes(1)).toString());

        assertThatCode(() -> SamlAssertionValidator.requireValidContract(response, expectation(NOW)))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsConditionsThatOutliveTheConfiguredTimeToLive() {
        Element response = response();
        String tooLate = NOW.plus(Duration.ofMinutes(5)).plus(Duration.ofMinutes(10)).toString();
        conditions(response).setAttribute("NotOnOrAfter", tooLate);
        confirmationData(response).setAttribute("NotOnOrAfter", tooLate);

        assertThatExceptionOfType(SamlResponderException.class)
                .isThrownBy(() -> SamlAssertionValidator.requireValidContract(response, expectation(NOW)))
                .withMessageContaining("time to live");
    }

    @Test
    void rejectsAResponseWithoutAnAuthnStatement() {
        Element response = response();
        Element assertion = (Element) response.getElementsByTagNameNS(ASSERTION_NAMESPACE, "Assertion").item(0);
        Element authnStatement =
                (Element) assertion.getElementsByTagNameNS(ASSERTION_NAMESPACE, "AuthnStatement").item(0);
        assertion.removeChild(authnStatement);

        assertThatExceptionOfType(SamlResponderException.class)
                .isThrownBy(() -> SamlAssertionValidator.requireValidContract(response, expectation(NOW)))
                .withMessageContaining("AuthnStatement");
    }

    private Element response() {
        SamlClient client = new SamlClient(42L, SP_ENTITY_ID, ACS_URL, null, null, Map.of());
        String xml = builder.build(client, ALICE, "_request-1");
        Document document = new SamlXmlParser().parse(xml.getBytes(StandardCharsets.UTF_8));
        return document.getDocumentElement();
    }

    private static SamlAssertionValidator.SamlAssertionExpectation expectation(Instant now) {
        return new SamlAssertionValidator.SamlAssertionExpectation(
                SP_ENTITY_ID, ACS_URL, "_request-1", now, Duration.ofMinutes(2), Duration.ofMinutes(5));
    }

    private static Element audience(Element response) {
        return (Element) response.getElementsByTagNameNS(ASSERTION_NAMESPACE, "Audience").item(0);
    }

    private static Element confirmationData(Element response) {
        return (Element) response.getElementsByTagNameNS(ASSERTION_NAMESPACE, "SubjectConfirmationData").item(0);
    }

    private static Element conditions(Element response) {
        return (Element) response.getElementsByTagNameNS(ASSERTION_NAMESPACE, "Conditions").item(0);
    }

    private static SamlProperties properties(Duration assertionTtl, Duration clockSkew) {
        return new SamlProperties(
                IDP_ENTITY_ID,
                URI.create("https://idp.example.com"),
                null,
                null,
                null,
                KEY_ID,
                URI.create("/login"),
                "satoken",
                assertionTtl,
                Duration.ofMinutes(15),
                clockSkew,
                false);
    }
}