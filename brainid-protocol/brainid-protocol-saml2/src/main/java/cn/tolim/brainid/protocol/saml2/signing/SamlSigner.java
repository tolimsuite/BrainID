package cn.tolim.brainid.protocol.saml2.signing;

import java.util.Base64;
import java.util.Objects;

import javax.xml.XMLConstants;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.crypto.signature.RsaPublicKeyJwk;
import cn.tolim.brainid.protocol.saml2.config.SamlOpenSaml;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public final class SamlSigner {

    private static final String PREFIX = "ds";

    private final CryptoFacade crypto;
    private final String keyId;

    public SamlSigner(CryptoFacade crypto, String keyId) {
        this.crypto = Objects.requireNonNull(crypto, "crypto must not be null");
        if (keyId == null || keyId.isBlank()) {
            throw new IllegalArgumentException("keyId must not be blank");
        }
        this.keyId = keyId;
        SamlOpenSaml.initialize();
    }

    public void sign(Element element, String referenceId) {
        if (referenceId == null || referenceId.isBlank()) {
            throw new IllegalArgumentException("referenceId must not be blank");
        }
        Document document = element.getOwnerDocument();
        byte[] digest = crypto.digests().sha256(XmlSignatures.canonicalize(element));
        Element signedInfo = signedInfo(document, referenceId, digest);
        byte[] signatureValue = crypto.signatures().sign(keyId, XmlSignatures.canonicalize(signedInfo));
        Element signature = signature(document, signedInfo, signatureValue);
        element.insertBefore(signature, element.getFirstChild());
    }

    private Element signedInfo(Document document, String referenceId, byte[] digest) {
        Element signedInfo = element(document, "SignedInfo");
        signedInfo.appendChild(algorithm(document, "CanonicalizationMethod", XmlSignatures.EXCLUSIVE_C14N));
        signedInfo.appendChild(algorithm(document, "SignatureMethod", XmlSignatures.RSA_SHA256));

        Element reference = element(document, "Reference");
        reference.setAttribute("URI", "#" + referenceId);
        Element transforms = element(document, "Transforms");
        transforms.appendChild(algorithm(document, "Transform", XmlSignatures.ENVELOPED_SIGNATURE));
        transforms.appendChild(algorithm(document, "Transform", XmlSignatures.EXCLUSIVE_C14N));
        reference.appendChild(transforms);
        reference.appendChild(algorithm(document, "DigestMethod", XmlSignatures.SHA256));
        Element digestValue = element(document, "DigestValue");
        digestValue.appendChild(document.createTextNode(Base64.getEncoder().encodeToString(digest)));
        reference.appendChild(digestValue);
        signedInfo.appendChild(reference);
        return signedInfo;
    }

    private Element signature(Document document, Element signedInfo, byte[] signatureValue) {
        Element signature = element(document, "Signature");
        signature.appendChild(signedInfo);
        Element signatureValueElement = element(document, "SignatureValue");
        signatureValueElement.appendChild(document.createTextNode(Base64.getEncoder().encodeToString(signatureValue)));
        signature.appendChild(signatureValueElement);
        signature.appendChild(keyInfo(document));
        return signature;
    }

    private Element keyInfo(Document document) {
        RsaPublicKeyJwk jwk = crypto.signatures().publicKeyJwk(keyId);
        Element keyInfo = element(document, "KeyInfo");
        Element keyValue = element(document, "KeyValue");
        Element rsaKeyValue = element(document, "RSAKeyValue");
        rsaKeyValue.appendChild(base64Binary(document, "Modulus", jwk.modulusBytes()));
        rsaKeyValue.appendChild(base64Binary(document, "Exponent", jwk.exponentBytes()));
        keyValue.appendChild(rsaKeyValue);
        keyInfo.appendChild(keyValue);
        return keyInfo;
    }

    private static Element base64Binary(Document document, String name, byte[] value) {
        Element element = element(document, name);
        element.appendChild(document.createTextNode(Base64.getEncoder().encodeToString(value)));
        return element;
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
}