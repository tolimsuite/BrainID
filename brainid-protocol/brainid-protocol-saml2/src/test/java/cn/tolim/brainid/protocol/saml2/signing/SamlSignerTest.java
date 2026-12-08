package cn.tolim.brainid.protocol.saml2.signing;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.StringReader;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlNodes;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

class SamlSignerTest {

    private static final String KEY_ID = "saml-signer-test";
    private static final String ASSERTION_NAMESPACE = "urn:oasis:names:tc:SAML:2.0:assertion";

    private CryptoFacade crypto;
    private SamlSigner signer;
    private SamlSignatureVerifier verifier;

    @BeforeEach
    void setUp() {
        crypto = CryptoFacade.create();
        crypto.signatures().ensureRsaKey(KEY_ID, 2048);
        signer = new SamlSigner(crypto, KEY_ID);
        verifier = new SamlSignatureVerifier(crypto);
    }

    @AfterEach
    void tearDown() {
        crypto.close();
    }

    @Test
    void signsAnAssertionAndVerifiesTheEnvelopedSignature() throws Exception {
        Element assertion = assertion("_assertion-1", "alice");

        signer.sign(assertion, "_assertion-1");

        assertThat(SamlXmlNodes.firstChild(
                        assertion, SamlXmlNodes.XML_SIGNATURE_NAMESPACE, "Signature"))
                .isPresent();
        assertThat(verifier.verify(assertion, KEY_ID)).isTrue();
    }

    @Test
    void detectsTamperedAssertionContent() throws Exception {
        Element assertion = assertion("_assertion-2", "alice");
        signer.sign(assertion, "_assertion-2");

        assertion.setTextContent("mallory");

        assertThat(verifier.verify(assertion, KEY_ID)).isFalse();
    }

    @Test
    void detectsTamperedSignatureValue() throws Exception {
        Element assertion = assertion("_assertion-3", "alice");
        signer.sign(assertion, "_assertion-3");
        Element signatureValue = SamlXmlNodes.firstChild(
                        assertion, SamlXmlNodes.XML_SIGNATURE_NAMESPACE, "Signature")
                .flatMap(signature -> SamlXmlNodes.firstChild(
                        signature, SamlXmlNodes.XML_SIGNATURE_NAMESPACE, "SignatureValue"))
                .orElseThrow();
        signatureValue.setTextContent("AAAA");

        assertThat(verifier.verify(assertion, KEY_ID)).isFalse();
    }

    @Test
    void rejectsSignaturesFromAnotherKey() throws Exception {
        Element assertion = assertion("_assertion-4", "alice");
        signer.sign(assertion, "_assertion-4");

        String otherKey = crypto.signatures().createRsaKey(2048);
        assertThat(verifier.verify(assertion, otherKey)).isFalse();
    }

    private static Element assertion(String id, String subject) throws Exception {
        String xml = "<saml:Assertion xmlns:saml=\"" + ASSERTION_NAMESPACE + "\" ID=\"" + id + "\">"
                + "<saml:Subject>" + subject + "</saml:Subject>"
                + "</saml:Assertion>";
        Document document = DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(new InputSource(new StringReader(xml)));
        return document.getDocumentElement();
    }
}