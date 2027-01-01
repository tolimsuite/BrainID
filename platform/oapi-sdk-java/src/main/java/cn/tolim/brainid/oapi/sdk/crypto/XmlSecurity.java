package cn.tolim.brainid.oapi.sdk.crypto;

import cn.tolim.brainid.oapi.sdk.error.InvalidToken;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXParseException;

/** Pure JDK secure XML parsing, exclusive C14N and enveloped XML DSig verification. */
public final class XmlSecurity {
    public static final String DSIG_NS = "http://www.w3.org/2000/09/xmldsig#";
    public static final String XENC_NS = "http://www.w3.org/2001/04/xmlenc#";
    public static final String EXC_C14N_URI = "http://www.w3.org/2001/10/xml-exc-c14n#";
    public static final String EXC_C14N_WITH_COMMENTS_URI = "http://www.w3.org/2001/10/xml-exc-c14n#WithComments";
    public static final String ENVELOPED_SIGNATURE_URI = "http://www.w3.org/2000/09/xmldsig#enveloped-signature";
    public static final String RSA_SHA256_URI = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha256";
    public static final String RSA_SHA384_URI = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha384";
    public static final String RSA_SHA512_URI = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha512";
    public static final String ECDSA_SHA256_URI = "http://www.w3.org/2001/04/xmldsig-more#ecdsa-sha256";
    public static final String ECDSA_SHA384_URI = "http://www.w3.org/2001/04/xmldsig-more#ecdsa-sha384";
    public static final String ECDSA_SHA512_URI = "http://www.w3.org/2001/04/xmldsig-more#ecdsa-sha512";
    public static final String SHA256_DIGEST_URI = "http://www.w3.org/2001/04/xmlenc#sha256";
    public static final String SHA384_DIGEST_URI = "http://www.w3.org/2001/04/xmldsig-more#sha384";
    public static final String SHA512_DIGEST_URI = "http://www.w3.org/2001/04/xmlenc#sha512";
    private static final String XML_NS = "http://www.w3.org/XML/1998/namespace";
    public static final int MAX_XML_DEPTH = 64;
    public static final int MAX_XML_NODES = 20000;

    private XmlSecurity() {
    }

    public static final class XmlException extends RuntimeException {
        public XmlException(String message) {
            super(message);
        }

        public XmlException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    public static Document parseXml(String xml) {
        if (xml == null) {
            throw new XmlException("empty XML");
        }
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setExpandEntityReferences(false);
            factory.setXIncludeAware(false);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setEntityResolver((publicId, systemId) -> new InputSource(new StringReader("")));
            builder.setErrorHandler(new ErrorHandler() {
                @Override
                public void warning(SAXParseException exception) {
                }

                @Override
                public void error(SAXParseException exception) throws SAXParseException {
                    throw exception;
                }

                @Override
                public void fatalError(SAXParseException exception) throws SAXParseException {
                    throw exception;
                }
            });
            Document document = builder.parse(new InputSource(new StringReader(xml)));
            checkXmlLimits(document);
            return document;
        } catch (XmlException e) {
            throw e;
        } catch (Exception e) {
            throw new XmlException("invalid XML", e);
        }
    }

    private static void checkXmlLimits(Document document) {
        Node root = document.getDocumentElement();
        if (root == null) {
            throw new XmlException("missing root element");
        }
        java.util.ArrayDeque<Object[]> stack = new java.util.ArrayDeque<>();
        stack.push(new Object[] {root, 1});
        int count = 0;
        while (!stack.isEmpty()) {
            Object[] current = stack.pop();
            Node node = (Node) current[0];
            int depth = (Integer) current[1];
            if (depth > MAX_XML_DEPTH) {
                throw new XmlException("XML nesting too deep");
            }
            count++;
            if (count > MAX_XML_NODES) {
                throw new XmlException("XML node limit exceeded");
            }
            for (Node child = node.getFirstChild(); child != null; child = child.getNextSibling()) {
                if (child instanceof Element) {
                    stack.push(new Object[] {child, depth + 1});
                }
            }
        }
    }

    public static Element rootElement(Document document) {
        if (document == null) {
            throw new XmlException("missing XML document");
        }
        Node root = document.getDocumentElement();
        if (!(root instanceof Element element)) {
            throw new XmlException("missing root element");
        }
        return element;
    }

    public static Element directChild(Element parent, String namespace, String localName) {
        if (parent == null) {
            return null;
        }
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element
                    && (localName == null || localName.equals(element.getLocalName() == null
                    ? element.getNodeName() : element.getLocalName()))
                    && (namespace == null || namespace.equals(element.getNamespaceURI()))) {
                return element;
            }
        }
        return null;
    }

    public static List<Element> directChildren(Element parent, String namespace, String localName) {
        List<Element> result = new ArrayList<>();
        if (parent == null) {
            return result;
        }
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element
                    && (localName == null || localName.equals(element.getLocalName() == null
                    ? element.getNodeName() : element.getLocalName()))
                    && (namespace == null || namespace.equals(element.getNamespaceURI()))) {
                result.add(element);
            }
        }
        return result;
    }

    public static Element singleDirectChild(Element parent, String namespace, String localName)
            throws InvalidToken {
        List<Element> children = directChildren(parent, namespace, localName);
        if (children.size() != 1) {
            throw new InvalidToken("invalid SAML XML structure");
        }
        return children.get(0);
    }

    public static List<Element> allElements(Element root) {
        List<Element> result = new ArrayList<>();
        collectElements(root, result);
        return result;
    }

    private static void collectElements(Element element, List<Element> output) {
        output.add(element);
        for (Node node = element.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element child) {
                collectElements(child, output);
            }
        }
    }

    public static String localName(Element element) {
        return element.getLocalName() == null ? element.getNodeName() : element.getLocalName();
    }

    public static String text(Element element) {
        return element == null ? null : element.getTextContent();
    }

    public static String trimmedText(Element element) {
        String value = text(element);
        return value == null ? null : value.trim();
    }

    public static void assertUniqueIds(Document... documents) throws InvalidToken {
        Map<String, Integer> ids = new HashMap<>();
        for (Document document : documents) {
            if (document == null) {
                continue;
            }
            Element root = document.getDocumentElement();
            if (root == null) {
                continue;
            }
            for (Element element : allElements(root)) {
                if (element.hasAttribute("ID")) {
                    String id = element.getAttribute("ID");
                    if (!id.isEmpty()) {
                        int count = ids.merge(id, 1, Integer::sum);
                        if (count > 1) {
                            throw new InvalidToken("duplicate XML ID");
                        }
                    }
                }
            }
        }
    }

    public static String escapeText(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '\r' -> out.append("&#xD;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    public static String escapeAttribute(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '"' -> out.append("&quot;");
                case '\t' -> out.append("&#x9;");
                case '\n' -> out.append("&#xA;");
                case '\r' -> out.append("&#xD;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    private static final class AttrInfo {
        final String namespace;
        final String localName;
        final String renderedName;
        final String value;

        AttrInfo(String namespace, String localName, String renderedName, String value) {
            this.namespace = namespace;
            this.localName = localName;
            this.renderedName = renderedName;
            this.value = value;
        }
    }

    /**
     * Exclusive XML canonicalization matching BrainID's xml_security implementation.
     * The skipped element (the enveloped Signature) is omitted from the output.
     */
    public static String exclusiveCanonicalize(Element element, Element skip,
                                               List<String> inclusivePrefixes, boolean withComments) {
        StringBuilder output = new StringBuilder();
        Map<String, String> rendered = new TreeMap<>();
        writeCanonical(element, rendered, skip, inclusivePrefixes, withComments, output, 0);
        return output.toString();
    }

    private static void writeCanonical(Element element, Map<String, String> parentRendered,
                                       Element skip, List<String> inclusivePrefixes, boolean withComments,
                                       StringBuilder output, int depth) {
        if (depth > MAX_XML_DEPTH) {
            throw new XmlException("XML canonicalization nesting too deep");
        }
        if (skip != null && element == skip) {
            return;
        }
        Map<String, String> rendered = new TreeMap<>(parentRendered);
        Map<String, String> utilized = new TreeMap<>();
        String name = element.getNodeName();
        String elementPrefix = element.getPrefix() == null ? "" : element.getPrefix();
        String elementNamespace = element.getNamespaceURI() == null ? "" : element.getNamespaceURI();
        utilized.put(elementPrefix, elementNamespace);

        List<AttrInfo> attributes = new ArrayList<>();
        NamedNodeMap attributeNodes = element.getAttributes();
        if (attributeNodes != null) {
            for (int i = 0; i < attributeNodes.getLength(); i++) {
                Node node = attributeNodes.item(i);
                if (!(node instanceof Attr attribute)) {
                    continue;
                }
                String attrName = attribute.getNodeName();
                if (attrName.equals("xmlns") || attrName.startsWith("xmlns:")) {
                    continue;
                }
                String namespace = attribute.getNamespaceURI() == null ? "" : attribute.getNamespaceURI();
                String localName = attribute.getLocalName() == null
                        ? attribute.getName() : attribute.getLocalName();
                String renderedName = attrName;
                if (!namespace.isEmpty() && !namespace.equals(XML_NS)) {
                    String prefix = attribute.getPrefix() == null ? "" : attribute.getPrefix();
                    utilized.put(prefix, namespace);
                }
                attributes.add(new AttrInfo(namespace, localName, renderedName, attribute.getValue()));
            }
        }
        if (inclusivePrefixes != null) {
            for (String prefix : inclusivePrefixes) {
                if (prefix == null || prefix.isEmpty() || prefix.equals("xml")) {
                    continue;
                }
                String lookupPrefix = prefix.equals("#default") ? null : prefix;
                String uri = element.lookupNamespaceURI(lookupPrefix);
                if (uri != null) {
                    utilized.put(prefix.equals("#default") ? "" : prefix, uri);
                }
            }
        }
        output.append('<').append(name);
        for (Map.Entry<String, String> entry : utilized.entrySet()) {
            String prefix = entry.getKey();
            String uri = entry.getValue();
            String already = rendered.get(prefix);
            if (Objects.equals(already, uri)) {
                continue;
            }
            if (prefix.isEmpty() && uri.isEmpty() && already == null) {
                continue;
            }
            if (prefix.isEmpty()) {
                output.append(" xmlns=\"");
            } else {
                output.append(" xmlns:").append(prefix).append("=\"");
            }
            output.append(escapeAttribute(uri)).append('"');
            rendered.put(prefix, uri);
        }
        attributes.sort((left, right) -> {
            int namespaceCompare = left.namespace.compareTo(right.namespace);
            if (namespaceCompare != 0) {
                return namespaceCompare;
            }
            return left.localName.compareTo(right.localName);
        });
        for (AttrInfo attribute : attributes) {
            output.append(' ').append(attribute.renderedName).append("=\"")
                    .append(escapeAttribute(attribute.value)).append('"');
        }
        output.append('>');
        for (Node node = element.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element child) {
                writeCanonical(child, rendered, skip, inclusivePrefixes, withComments, output, depth + 1);
            } else if (node.getNodeType() == Node.TEXT_NODE || node.getNodeType() == Node.CDATA_SECTION_NODE) {
                output.append(escapeText(node.getNodeValue()));
            } else if (node.getNodeType() == Node.COMMENT_NODE) {
                if (withComments) {
                    output.append("<!--").append(node.getNodeValue()).append("-->");
                }
            } else if (node.getNodeType() == Node.PROCESSING_INSTRUCTION_NODE) {
                output.append("<?").append(node.getNodeName());
                String value = node.getNodeValue();
                if (value != null && !value.isEmpty()) {
                    output.append(' ').append(value);
                }
                output.append("?>");
            }
        }
        output.append("</").append(name).append('>');
    }

    public static boolean hasDirectSignature(Element root) {
        return !directChildren(root, DSIG_NS, "Signature").isEmpty();
    }

    public static Element directSignature(Element root) throws InvalidToken {
        List<Element> signatures = directChildren(root, DSIG_NS, "Signature");
        if (signatures.size() > 1) {
            throw new InvalidToken("multiple XML signatures");
        }
        return signatures.isEmpty() ? null : signatures.get(0);
    }

    public static void validateEnvelopedSignature(Element signedElement, Element signatureElement,
                                                  PublicKey publicKey) throws InvalidToken {
        if (signedElement == null || signatureElement == null || publicKey == null) {
            throw new InvalidToken("missing XML signature material");
        }
        if (!(signatureElement.getParentNode() instanceof Element parent) || parent != signedElement) {
            throw new InvalidToken("invalid XML signature placement");
        }
        Element signedInfo = singleDirectChild(signatureElement, DSIG_NS, "SignedInfo");
        Element canonicalizationMethod = singleDirectChild(signedInfo, DSIG_NS, "CanonicalizationMethod");
        String canonicalizationAlgorithm = canonicalizationMethod.getAttribute("Algorithm");
        boolean signedInfoWithComments;
        if (EXC_C14N_URI.equals(canonicalizationAlgorithm)) {
            signedInfoWithComments = false;
        } else if (EXC_C14N_WITH_COMMENTS_URI.equals(canonicalizationAlgorithm)) {
            signedInfoWithComments = true;
        } else {
            throw new InvalidToken("unsupported XML canonicalization algorithm");
        }
        List<String> signedInfoPrefixes = inclusivePrefixes(canonicalizationMethod);
        Element signatureMethod = singleDirectChild(signedInfo, DSIG_NS, "SignatureMethod");
        String signatureAlgorithmUri = signatureMethod.getAttribute("Algorithm");
        String jcaSignatureAlgorithm = signatureAlgorithm(signatureAlgorithmUri);
        if (jcaSignatureAlgorithm == null) {
            throw new InvalidToken("unsupported XML signature algorithm");
        }
        String canonicalSignedInfo = exclusiveCanonicalize(
                signedInfo, null, signedInfoPrefixes, signedInfoWithComments);
        Element signatureValueElement = singleDirectChild(signatureElement, DSIG_NS, "SignatureValue");
        byte[] signatureBytes;
        try {
            signatureBytes = decodeBase64Xml(trimmedText(signatureValueElement));
        } catch (RuntimeException e) {
            throw new InvalidToken("invalid XML signature value");
        }
        boolean signatureValid;
        try {
            Signature verifier = Signature.getInstance(jcaSignatureAlgorithm);
            verifier.initVerify(publicKey);
            verifier.update(canonicalSignedInfo.getBytes(StandardCharsets.UTF_8));
            signatureValid = verifier.verify(signatureBytes);
        } catch (Exception e) {
            throw new InvalidToken("SAML signature verification failed");
        }
        if (!signatureValid) {
            throw new InvalidToken("SAML signature invalid");
        }

        List<Element> references = directChildren(signedInfo, DSIG_NS, "Reference");
        if (references.size() != 1) {
            throw new InvalidToken("invalid XML signature reference count");
        }
        Element reference = references.get(0);
        String uri = reference.hasAttribute("URI") ? reference.getAttribute("URI") : "";
        Element referenced = signedElement;
        if (!uri.isEmpty()) {
            if (!uri.startsWith("#") || uri.length() == 1) {
                throw new InvalidToken("unsupported XML signature reference URI");
            }
            String id = uri.substring(1);
            Element documentRoot = signedElement.getOwnerDocument().getDocumentElement();
            Element found = null;
            int matches = 0;
            for (Element candidate : allElements(documentRoot)) {
                if (candidate.hasAttribute("ID") && id.equals(candidate.getAttribute("ID"))) {
                    matches++;
                    found = candidate;
                }
            }
            if (matches != 1 || found != signedElement) {
                throw new InvalidToken("invalid XML signature reference target");
            }
            referenced = found;
        }
        Element transforms = singleDirectChild(reference, DSIG_NS, "Transforms");
        List<Element> transformElements = new ArrayList<>();
        for (Node child = transforms.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element) {
                transformElements.add(element);
            }
        }
        if (transformElements.isEmpty() || transformElements.size() > 2) {
            throw new InvalidToken("invalid XML signature transforms");
        }
        boolean enveloped = false;
        boolean referenceCanonicalizationFound = false;
        boolean referenceWithComments = false;
        List<String> referencePrefixes = List.of();
        for (Element transform : transformElements) {
            if (!DSIG_NS.equals(transform.getNamespaceURI()) || !"Transform".equals(localName(transform))) {
                throw new InvalidToken("invalid XML signature transform");
            }
            String algorithm = transform.getAttribute("Algorithm");
            if (ENVELOPED_SIGNATURE_URI.equals(algorithm)) {
                if (enveloped) {
                    throw new InvalidToken("duplicate XML enveloped transform");
                }
                enveloped = true;
            } else if (EXC_C14N_URI.equals(algorithm)) {
                if (referenceCanonicalizationFound) {
                    throw new InvalidToken("duplicate XML canonicalization transform");
                }
                referenceCanonicalizationFound = true;
                referenceWithComments = false;
                referencePrefixes = inclusivePrefixes(transform);
            } else if (EXC_C14N_WITH_COMMENTS_URI.equals(algorithm)) {
                if (referenceCanonicalizationFound) {
                    throw new InvalidToken("duplicate XML canonicalization transform");
                }
                referenceCanonicalizationFound = true;
                referenceWithComments = true;
                referencePrefixes = inclusivePrefixes(transform);
            } else {
                throw new InvalidToken("unsupported XML signature transform");
            }
        }
        if (!enveloped || !referenceCanonicalizationFound) {
            throw new InvalidToken("unsupported XML signature transforms");
        }
        Element digestMethod = singleDirectChild(reference, DSIG_NS, "DigestMethod");
        String digestAlgorithmUri = digestMethod.getAttribute("Algorithm");
        String digestAlgorithm = digestAlgorithm(digestAlgorithmUri);
        if (digestAlgorithm == null) {
            throw new InvalidToken("unsupported XML digest algorithm");
        }
        String canonicalReferenced = exclusiveCanonicalize(
                referenced, signatureElement, referencePrefixes, referenceWithComments);
        Element digestValueElement = singleDirectChild(reference, DSIG_NS, "DigestValue");
        byte[] declaredDigest;
        try {
            declaredDigest = decodeBase64Xml(trimmedText(digestValueElement));
        } catch (RuntimeException e) {
            throw new InvalidToken("invalid XML digest value");
        }
        byte[] computedDigest;
        try {
            computedDigest = MessageDigest.getInstance(digestAlgorithm)
                    .digest(canonicalReferenced.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new InvalidToken("XML digest unavailable");
        }
        if (!MessageDigest.isEqual(computedDigest, declaredDigest)) {
            throw new InvalidToken("SAML digest invalid");
        }
    }

    private static String signatureAlgorithm(String uri) {
        return switch (uri == null ? "" : uri) {
            case RSA_SHA256_URI -> "SHA256withRSA";
            case RSA_SHA384_URI -> "SHA384withRSA";
            case RSA_SHA512_URI -> "SHA512withRSA";
            case ECDSA_SHA256_URI -> "SHA256withECDSA";
            case ECDSA_SHA384_URI -> "SHA384withECDSA";
            case ECDSA_SHA512_URI -> "SHA512withECDSA";
            default -> null;
        };
    }

    private static String digestAlgorithm(String uri) {
        return switch (uri == null ? "" : uri) {
            case SHA256_DIGEST_URI -> "SHA-256";
            case SHA384_DIGEST_URI -> "SHA-384";
            case SHA512_DIGEST_URI -> "SHA-512";
            default -> null;
        };
    }

    private static List<String> inclusivePrefixes(Element methodOrTransform) {
        List<String> prefixes = new ArrayList<>();
        for (Node child = methodOrTransform.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (!(child instanceof Element element)) {
                continue;
            }
            if (EXC_C14N_URI.equals(element.getNamespaceURI())
                    && "InclusiveNamespaces".equals(localName(element))
                    && element.hasAttribute("PrefixList")) {
                String list = element.getAttribute("PrefixList").trim();
                if (!list.isEmpty()) {
                    for (String prefix : list.split("\\s+")) {
                        if (!prefix.isEmpty()) {
                            prefixes.add(prefix);
                        }
                    }
                }
            }
        }
        return prefixes;
    }

    private static byte[] decodeBase64Xml(String value) {
        if (value == null) {
            throw new IllegalArgumentException("empty base64");
        }
        String compact = value.replaceAll("\\s", "");
        if (compact.isEmpty()) {
            throw new IllegalArgumentException("empty base64");
        }
        return Base64.getDecoder().decode(compact);
    }
}
