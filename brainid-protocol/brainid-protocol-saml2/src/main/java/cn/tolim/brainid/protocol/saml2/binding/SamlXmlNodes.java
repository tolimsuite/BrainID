package cn.tolim.brainid.protocol.saml2.binding;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public final class SamlXmlNodes {

    public static final String XML_SIGNATURE_NAMESPACE = "http://www.w3.org/2000/09/xmldsig#";

    public static List<Element> children(Element parent, String namespace, String localName) {
        List<Element> children = new ArrayList<>();
        NodeList nodes = parent.getChildNodes();
        for (int index = 0; index < nodes.getLength(); index++) {
            Node node = nodes.item(index);
            if (node.getNodeType() == Node.ELEMENT_NODE
                    && namespace.equals(node.getNamespaceURI())
                    && localName.equals(node.getLocalName())) {
                children.add((Element) node);
            }
        }
        return children;
    }

    public static Optional<Element> firstChild(Element parent, String namespace, String localName) {
        return children(parent, namespace, localName).stream().findFirst();
    }

    public static Optional<Element> findById(Document document, String id) {
        Element root = document.getDocumentElement();
        if (root == null) {
            return Optional.empty();
        }
        if (id.equals(root.getAttribute("ID"))) {
            return Optional.of(root);
        }
        for (Element child : elementChildren(root)) {
            Optional<Element> match = findById(child, id);
            if (match.isPresent()) {
                return match;
            }
        }
        return Optional.empty();
    }

    public static void removeChildren(Element parent, String namespace, String localName) {
        for (Element child : children(parent, namespace, localName)) {
            parent.removeChild(child);
        }
    }

    // SAML identifiers must be unique per message; a repeated ID is the precondition for signature wrapping.
    public static boolean hasDuplicateId(Document document) {
        Element root = document.getDocumentElement();
        return root != null && hasDuplicateId(root, new HashSet<>());
    }

    private static boolean hasDuplicateId(Element element, Set<String> seen) {
        String id = element.getAttribute("ID");
        if (!id.isEmpty() && !seen.add(id)) {
            return true;
        }
        for (Element child : elementChildren(element)) {
            if (hasDuplicateId(child, seen)) {
                return true;
            }
        }
        return false;
    }

    private static Optional<Element> findById(Element element, String id) {
        if (id.equals(element.getAttribute("ID"))) {
            return Optional.of(element);
        }
        for (Element child : elementChildren(element)) {
            Optional<Element> match = findById(child, id);
            if (match.isPresent()) {
                return match;
            }
        }
        return Optional.empty();
    }

    private static List<Element> elementChildren(Element parent) {
        List<Element> elements = new ArrayList<>();
        NodeList nodes = parent.getChildNodes();
        for (int index = 0; index < nodes.getLength(); index++) {
            Node node = nodes.item(index);
            if (node.getNodeType() == Node.ELEMENT_NODE) {
                elements.add((Element) node);
            }
        }
        return elements;
    }

    private SamlXmlNodes() {
    }
}