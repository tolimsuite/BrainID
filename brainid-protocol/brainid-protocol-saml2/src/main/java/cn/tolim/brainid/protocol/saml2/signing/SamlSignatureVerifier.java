package cn.tolim.brainid.protocol.saml2.signing;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlNodes;
import cn.tolim.brainid.protocol.saml2.config.SamlOpenSaml;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

public final class SamlSignatureVerifier {

    private final CryptoFacade crypto;

    public SamlSignatureVerifier(CryptoFacade crypto) {
        this.crypto = Objects.requireNonNull(crypto, "crypto must not be null");
        SamlOpenSaml.initialize();
    }

    public boolean verify(Element signedElement, String keyId) {
        String signedId = signedElement.getAttribute("ID");
        if (signedId.isBlank() || SamlXmlNodes.hasDuplicateId(signedElement.getOwnerDocument())) {
            return false;
        }
        List<Element> signatures = children(signedElement, "Signature");
        if (signatures.size() != 1) {
            return false;
        }
        Element signature = signatures.getFirst();
        Element signedInfo = firstChild(signature, "SignedInfo");
        if (signedInfo == null) {
            return false;
        }
        String canonicalization = algorithm(firstChild(signedInfo, "CanonicalizationMethod"));
        if (!XmlSignatures.isCanonicalizationAlgorithm(canonicalization)) {
            return false;
        }
        if (!XmlSignatures.RSA_SHA256.equals(algorithm(firstChild(signedInfo, "SignatureMethod")))) {
            return false;
        }
        byte[] signatureValue = base64(firstChild(signature, "SignatureValue"));
        if (signatureValue == null) {
            return false;
        }
        byte[] canonicalSignedInfo = XmlSignatures.canonicalize(signedInfo, canonicalization);
        if (!crypto.signatures().verify(keyId, canonicalSignedInfo, signatureValue)) {
            return false;
        }
        return verifyReference(signedInfo, signedElement, signature, signedId);
    }

    private boolean verifyReference(Element signedInfo, Element signedElement, Element signature, String signedId) {
        List<Element> references = children(signedInfo, "Reference");
        if (references.size() != 1) {
            return false;
        }
        Element reference = references.getFirst();
        if (!("#" + signedId).equals(reference.getAttribute("URI"))) {
            return false;
        }
        List<String> transforms = transforms(reference);
        if (transforms == null
                || !transforms.contains(XmlSignatures.ENVELOPED_SIGNATURE)
                || countCanonicalization(transforms) > 1) {
            return false;
        }
        if (!XmlSignatures.SHA256.equals(algorithm(firstChild(reference, "DigestMethod")))) {
            return false;
        }
        byte[] expectedDigest = base64(firstChild(reference, "DigestValue"));
        if (expectedDigest == null) {
            return false;
        }
        byte[] canonical = canonicalReferenceTarget(signedElement, signature, transforms);
        return crypto.constantTime().matches(crypto.digests().sha256(canonical), expectedDigest);
    }

    private byte[] canonicalReferenceTarget(Element target, Element signature, List<String> transforms) {
        String canonicalization = canonicalization(transforms);
        Node previousSibling = signature.getPreviousSibling();
        target.removeChild(signature);
        try {
            return XmlSignatures.canonicalize(target, canonicalization);
        } finally {
            target.insertBefore(signature, previousSibling == null ? target.getFirstChild() : previousSibling.getNextSibling());
        }
    }

    private static List<String> transforms(Element reference) {
        Element transforms = firstChild(reference, "Transforms");
        if (transforms == null) {
            return null;
        }
        List<String> algorithms = new ArrayList<>();
        for (Element transform : children(transforms, "Transform")) {
            String algorithm = algorithm(transform);
            boolean supported = XmlSignatures.ENVELOPED_SIGNATURE.equals(algorithm)
                    || XmlSignatures.isCanonicalizationAlgorithm(algorithm);
            if (!supported) {
                return null;
            }
            algorithms.add(algorithm);
        }
        return algorithms;
    }

    private static int countCanonicalization(List<String> transforms) {
        return (int) transforms.stream().filter(XmlSignatures::isCanonicalizationAlgorithm).count();
    }

    private static String canonicalization(List<String> transforms) {
        String canonicalization = XmlSignatures.INCLUSIVE_C14N;
        for (String transform : transforms) {
            if (XmlSignatures.isCanonicalizationAlgorithm(transform)) {
                canonicalization = transform;
            }
        }
        return canonicalization;
    }

    private static String algorithm(Element element) {
        return element == null ? null : element.getAttribute("Algorithm");
    }

    private static byte[] base64(Element element) {
        if (element == null) {
            return null;
        }
        String text = element.getTextContent();
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Base64.getDecoder().decode(text.strip());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static Element firstChild(Element parent, String localName) {
        return SamlXmlNodes.firstChild(parent, XmlSignatures.NAMESPACE, localName).orElse(null);
    }

    private static List<Element> children(Element parent, String localName) {
        return SamlXmlNodes.children(parent, XmlSignatures.NAMESPACE, localName);
    }
}