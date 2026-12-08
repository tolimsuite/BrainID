package cn.tolim.brainid.protocol.saml2.signing;

import java.util.Base64;
import java.util.List;

import javax.xml.XMLConstants;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

// Builds envelope signatures with caller-chosen references so the verifier can be tested against them.
public final class TestSignatureBuilder {

    private static final String PREFIX = "ds";

    public static Element build(
            Document document,
            String referenceUri,
            byte[] digest,
            List<String> transforms,
            int referenceCount,
            CryptoFacade crypto,
            String keyId) {
        Element signedInfo = element(document, "SignedInfo");
        signedInfo.appendChild(algorithm(document, "CanonicalizationMethod", XmlSignatures.EXCLUSIVE_C14N));
        signedInfo.appendChild(algorithm(document, "SignatureMethod", XmlSignatures.RSA_SHA256));
        for (int index = 0; index < referenceCount; index++) {
            signedInfo.appendChild(reference(document, referenceUri, digest, transforms));
        }
        byte[] signatureValue = crypto.signatures().sign(
                keyId, XmlSignatures.canonicalize(signedInfo, XmlSignatures.EXCLUSIVE_C14N));
        Element signature = element(document, "Signature");
        signature.appendChild(signedInfo);
        Element signatureValueElement = element(document, "SignatureValue");
        signatureValueElement.appendChild(
                document.createTextNode(Base64.getEncoder().encodeToString(signatureValue)));
        signature.appendChild(signatureValueElement);
        return signature;
    }

    private static Element reference(Document document, String referenceUri, byte[] digest, List<String> transforms) {
        Element reference = element(document, "Reference");
        reference.setAttribute("URI", referenceUri);
        Element transformElements = element(document, "Transforms");
        for (String transform : transforms) {
            transformElements.appendChild(algorithm(document, "Transform", transform));
        }
        reference.appendChild(transformElements);
        reference.appendChild(algorithm(document, "DigestMethod", XmlSignatures.SHA256));
        Element digestValue = element(document, "DigestValue");
        digestValue.appendChild(document.createTextNode(Base64.getEncoder().encodeToString(digest)));
        reference.appendChild(digestValue);
        return reference;
    }

    private static Element algorithm(Document document, String name, String algorithm) {
        Element element = element(document, name);
        element.setAttribute("Algorithm", algorithm);
        return element;
    }

    private static Element element(Document document, String name) {
        Element element = document.createElementNS(XmlSignatures.NAMESPACE, PREFIX + ":" + name);
        element.setAttributeNS(XMLConstants.XMLNS_ATTRIBUTE_NS_URI, "xmlns:" + PREFIX, XmlSignatures.NAMESPACE);
        return element;
    }

    private TestSignatureBuilder() {
    }
}