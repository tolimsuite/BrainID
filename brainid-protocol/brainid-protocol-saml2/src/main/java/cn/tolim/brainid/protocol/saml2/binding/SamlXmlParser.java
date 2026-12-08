package cn.tolim.brainid.protocol.saml2.binding;

import java.io.ByteArrayInputStream;
import java.io.IOException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import cn.tolim.brainid.protocol.saml2.config.SamlOpenSaml;
import org.opensaml.core.xml.XMLObject;
import org.opensaml.core.xml.config.XMLObjectProviderRegistrySupport;
import org.opensaml.core.xml.io.Unmarshaller;
import org.opensaml.core.xml.io.UnmarshallingException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

public final class SamlXmlParser {

    private static final String DISALLOW_DOCTYPE_DECLARATION =
            "http://apache.org/xml/features/disallow-doctype-decl";
    private static final String EXTERNAL_GENERAL_ENTITIES =
            "http://xml.org/sax/features/external-general-entities";
    private static final String EXTERNAL_PARAMETER_ENTITIES =
            "http://xml.org/sax/features/external-parameter-entities";
    private static final String LOAD_EXTERNAL_DTD =
            "http://apache.org/xml/features/nonvalidating/load-external-dtd";

    public SamlXmlParser() {
        SamlOpenSaml.initialize();
    }

    public Document parse(byte[] xml) {
        DocumentBuilder builder = newDocumentBuilder();
        builder.setErrorHandler(new RejectingErrorHandler());
        builder.setEntityResolver(SamlXmlParser::rejectExternalEntity);
        try {
            return builder.parse(new ByteArrayInputStream(xml));
        } catch (SAXException | IOException e) {
            throw new SamlXmlException("SAML XML is not well-formed", e);
        }
    }

    public XMLObject unmarshal(Document document) {
        Element root = document.getDocumentElement();
        if (root == null) {
            throw new SamlXmlException("SAML XML has no root element");
        }
        Unmarshaller unmarshaller = XMLObjectProviderRegistrySupport.getUnmarshallerFactory().getUnmarshaller(root);
        if (unmarshaller == null) {
            throw new SamlXmlException(
                    "unsupported SAML XML element: {" + root.getNamespaceURI() + "}" + root.getLocalName());
        }
        try {
            return unmarshaller.unmarshall(root);
        } catch (UnmarshallingException e) {
            throw new SamlXmlException("SAML XML cannot be unmarshalled", e);
        }
    }

    private static DocumentBuilder newDocumentBuilder() {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setValidating(false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature(DISALLOW_DOCTYPE_DECLARATION, true);
            factory.setFeature(EXTERNAL_GENERAL_ENTITIES, false);
            factory.setFeature(EXTERNAL_PARAMETER_ENTITIES, false);
            factory.setFeature(LOAD_EXTERNAL_DTD, false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            return factory.newDocumentBuilder();
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException("cannot create the secure SAML XML parser", e);
        }
    }

    private static InputSource rejectExternalEntity(String publicId, String systemId) throws SAXException {
        throw new SAXException("external XML entities are not allowed in SAML messages");
    }

    private static final class RejectingErrorHandler implements ErrorHandler {

        @Override
        public void warning(SAXParseException exception) {
        }

        @Override
        public void error(SAXParseException exception) throws SAXException {
            throw exception;
        }

        @Override
        public void fatalError(SAXParseException exception) throws SAXException {
            throw exception;
        }
    }
}