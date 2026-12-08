package cn.tolim.brainid.protocol.saml2.signing;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.StringReader;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

class SamlSignatureVerifierTest {

    private static final String KEY_ID = "saml-verifier-test";
    private static final String ASSERTION_NAMESPACE = "urn:oasis:names:tc:SAML:2.0:assertion";

    private CryptoFacade crypto;
    private SamlSignatureVerifier verifier;

    @BeforeEach
    void setUp() {
        crypto = CryptoFacade.create();
        crypto.signatures().ensureRsaKey(KEY_ID, 2048);
        verifier = new SamlSignatureVerifier(crypto);
    }

    @AfterEach
    void tearDown() {
        crypto.close();
    }

    @Test
    void acceptsASignatureThatCoversTheWholeSignedElement() throws Exception {
        Element assertion = assertion("_assertion-1");

        attachSignature(assertion, "#_assertion-1", digestOf(assertion));

        assertThat(verifier.verify(assertion, KEY_ID)).isTrue();
    }

    @Test
    void rejectsAnElementWithoutAnIdentifier() throws Exception {
        Element assertion = assertion("_assertion-2");
        assertion.removeAttribute("ID");

        assertThat(verifier.verify(assertion, KEY_ID)).isFalse();
    }

    @Test
    void rejectsAReferenceThatTargetsAnotherElement() throws Exception {
        Element assertion = assertion("_assertion-3");
        Element other = (Element) assertion.cloneNode(true);
        other.setAttribute("ID", "_other");
        assertion.appendChild(other);

        attachSignature(assertion, "#_other", digestOf(assertion));

        assertThat(verifier.verify(assertion, KEY_ID)).isFalse();
    }

    @Test
    void rejectsADigestComputedOverAnotherElement() throws Exception {
        Element assertion = assertion("_assertion-4");

        attachSignature(assertion, "#_assertion-4", digestOf(assertion("_decoy-4")));

        assertThat(verifier.verify(assertion, KEY_ID)).isFalse();
    }

    @Test
    void rejectsADocumentThatRepeatsAnIdentifier() throws Exception {
        Element assertion = assertion("_assertion-5");
        attachSignature(assertion, "#_assertion-5", digestOf(assertion));
        Element duplicate = assertion.getOwnerDocument()
                .createElementNS(ASSERTION_NAMESPACE, "saml:Assertion");
        duplicate.setAttribute("ID", "_assertion-5");
        assertion.appendChild(duplicate);

        assertThat(verifier.verify(assertion, KEY_ID)).isFalse();
    }

    @Test
    void rejectsAMessageThatCarriesTwoSignatures() throws Exception {
        Element assertion = assertion("_assertion-6");
        attachSignature(assertion, "#_assertion-6", digestOf(assertion));
        Node signature = assertion.getElementsByTagNameNS(XmlSignatures.NAMESPACE, "Signature").item(0);
        assertion.insertBefore(signature.cloneNode(true), signature);

        assertThat(verifier.verify(assertion, KEY_ID)).isFalse();
    }

    @Test
    void rejectsASignatureWithMoreThanOneReference() throws Exception {
        Element assertion = assertion("_assertion-7");
        assertion.insertBefore(
                TestSignatureBuilder.build(
                        assertion.getOwnerDocument(),
                        "#_assertion-7",
                        digestOf(assertion),
                        List.of(XmlSignatures.ENVELOPED_SIGNATURE, XmlSignatures.EXCLUSIVE_C14N),
                        2,
                        crypto,
                        KEY_ID),
                assertion.getFirstChild());

        assertThat(verifier.verify(assertion, KEY_ID)).isFalse();
    }

    @Test
    void rejectsASignatureWithoutTheEnvelopedTransform() throws Exception {
        Element assertion = assertion("_assertion-8");
        assertion.insertBefore(
                TestSignatureBuilder.build(
                        assertion.getOwnerDocument(),
                        "#_assertion-8",
                        digestOf(assertion),
                        List.of(XmlSignatures.EXCLUSIVE_C14N),
                        1,
                        crypto,
                        KEY_ID),
                assertion.getFirstChild());

        assertThat(verifier.verify(assertion, KEY_ID)).isFalse();
    }

    @Test
    void rejectsASignaturePlacedOnAnElementItDoesNotCover() throws Exception {
        Element signed = assertion("_assertion-10");
        attachSignature(signed, "#_assertion-10", digestOf(signed));
        Node signature = signed.getElementsByTagNameNS(XmlSignatures.NAMESPACE, "Signature").item(0);

        Element forged = assertion("_assertion-11");
        forged.insertBefore(forged.getOwnerDocument().importNode(signature, true), forged.getFirstChild());

        assertThat(verifier.verify(forged, KEY_ID)).isFalse();
    }

    private void attachSignature(Element element, String referenceUri, byte[] digest) {
        element.insertBefore(signature(element, referenceUri, digest), element.getFirstChild());
    }

    private Element signature(Element element, String referenceUri, byte[] digest) {
        return TestSignatureBuilder.build(
                element.getOwnerDocument(),
                referenceUri,
                digest,
                List.of(XmlSignatures.ENVELOPED_SIGNATURE, XmlSignatures.EXCLUSIVE_C14N),
                1,
                crypto,
                KEY_ID);
    }

    private byte[] digestOf(Element element) {
        return crypto.digests().sha256(XmlSignatures.canonicalize(element, XmlSignatures.EXCLUSIVE_C14N));
    }

    private static Element assertion(String id) throws Exception {
        String xml = "<saml:Assertion xmlns:saml=\"" + ASSERTION_NAMESPACE + "\" ID=\"" + id + "\">"
                + "<saml:Subject>" + id + "</saml:Subject>"
                + "</saml:Assertion>";
        Document document = DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(new InputSource(new StringReader(xml)));
        return document.getDocumentElement();
    }
}