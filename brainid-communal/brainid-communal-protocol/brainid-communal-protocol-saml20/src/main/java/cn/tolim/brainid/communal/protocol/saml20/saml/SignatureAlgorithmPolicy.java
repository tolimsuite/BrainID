package cn.tolim.brainid.communal.protocol.saml20.saml;

import org.opensaml.core.xml.config.XMLObjectProviderRegistrySupport;
import org.opensaml.core.xml.io.MarshallingException;
import org.opensaml.security.SecurityException;
import org.opensaml.xmlsec.signature.Signature;
import org.opensaml.xmlsec.signature.support.SignatureConstants;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class SignatureAlgorithmPolicy {

    private static final String XMLDSIG_NAMESPACE = "http://www.w3.org/2000/09/xmldsig#";
    private static final String ALGORITHM_ATTRIBUTE = "Algorithm";

    private static final Map<String, String> SIGNATURE_ALGORITHMS = Map.of(
            "RSAWITHSHA256", SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256,
            "RSASHA256", SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256,
            "RS256", SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256,
            "RSAWITHSHA384", SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA384,
            "RSASHA384", SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA384,
            "RS384", SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA384,
            "RSAWITHSHA512", SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA512,
            "RSASHA512", SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA512,
            "RS512", SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA512
    );

    private static final Map<String, String> DIGEST_ALGORITHMS = Map.of(
            "SHA256", SignatureConstants.ALGO_ID_DIGEST_SHA256,
            "SHA384", SignatureConstants.ALGO_ID_DIGEST_SHA384,
            "SHA512", SignatureConstants.ALGO_ID_DIGEST_SHA512
    );

    private static final Set<String> ALLOWED_SIGNATURE_URIS = Set.of(
            SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256,
            SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA384,
            SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA512
    );

    private static final Set<String> ALLOWED_DIGEST_URIS = Set.of(
            SignatureConstants.ALGO_ID_DIGEST_SHA256,
            SignatureConstants.ALGO_ID_DIGEST_SHA384,
            SignatureConstants.ALGO_ID_DIGEST_SHA512
    );

    private SignatureAlgorithmPolicy() {
    }

    public static String signatureAlgorithmUri(String configuredAlgorithm) {
        String uri = lookup(configuredAlgorithm, SIGNATURE_ALGORITHMS);
        if (uri == null) {
            throw new IllegalArgumentException(
                    "SAML signature algorithm is not allowed: " + configuredAlgorithm);
        }
        return uri;
    }

    public static String digestAlgorithmUri(String configuredDigest) {
        String uri = lookup(configuredDigest, DIGEST_ALGORITHMS);
        if (uri == null) {
            throw new IllegalArgumentException(
                    "SAML digest algorithm is not allowed: " + configuredDigest);
        }
        return uri;
    }

    public static String redirectSignatureAlgorithmUri(String configuredAlgorithm) {
        if (configuredAlgorithm != null && ALLOWED_SIGNATURE_URIS.contains(configuredAlgorithm)) {
            return configuredAlgorithm;
        }
        return signatureAlgorithmUri(configuredAlgorithm);
    }

    public static void validateInboundSignature(Signature signature) throws SecurityException {
        if (signature == null) {
            throw new SecurityException("SAML signature is missing.");
        }
        Element signatureElement = signatureElement(signature);
        String signatureAlgorithm = signature.getSignatureAlgorithm();
        if (signatureAlgorithm == null) {
            signatureAlgorithm = firstAlgorithm(signatureElement, "SignatureMethod");
        }
        if (!ALLOWED_SIGNATURE_URIS.contains(signatureAlgorithm)) {
            throw new SecurityException("SAML signature algorithm is not allowed.");
        }

        NodeList digestMethods = signatureElement.getElementsByTagNameNS(
                XMLDSIG_NAMESPACE, "DigestMethod");
        if (digestMethods.getLength() == 0) {
            throw new SecurityException("SAML signature digest algorithm is missing.");
        }
        for (int index = 0; index < digestMethods.getLength(); index++) {
            Node digestMethod = digestMethods.item(index);
            NamedNodeMap attributes = digestMethod.getAttributes();
            Node algorithm = attributes == null ? null : attributes.getNamedItem(ALGORITHM_ATTRIBUTE);
            if (algorithm == null || !ALLOWED_DIGEST_URIS.contains(algorithm.getNodeValue())) {
                throw new SecurityException("SAML signature digest algorithm is not allowed.");
            }
        }
    }

    private static String lookup(String configured, Map<String, String> allowed) {
        if (configured == null || configured.isBlank()) {
            return null;
        }
        if (allowed.containsValue(configured)) {
            return configured;
        }
        String normalized = configured.toUpperCase(Locale.ROOT)
                .replace("-", "")
                .replace("_", "")
                .replace(" ", "");
        return allowed.get(normalized);
    }

    private static Element signatureElement(Signature signature) throws SecurityException {
        Element element = signature.getDOM();
        if (element != null) {
            return element;
        }
        try {
            return XMLObjectProviderRegistrySupport.getMarshallerFactory()
                    .getMarshaller(signature).marshall(signature);
        } catch (MarshallingException e) {
            throw new SecurityException("SAML signature could not be inspected.", e);
        }
    }

    private static String firstAlgorithm(Element signatureElement, String elementName) {
        NodeList elements = signatureElement.getElementsByTagNameNS(XMLDSIG_NAMESPACE, elementName);
        if (elements.getLength() == 0) {
            return null;
        }
        NamedNodeMap attributes = elements.item(0).getAttributes();
        Node algorithm = attributes == null ? null : attributes.getNamedItem(ALGORITHM_ATTRIBUTE);
        return algorithm == null ? null : algorithm.getNodeValue();
    }
}