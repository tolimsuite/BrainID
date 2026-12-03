package cn.tolim.brainid.communal.core.pretty;

import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.io.StringReader;

public class XmlPretty implements Pretty {

    private static final Logger _logger = LoggerFactory.getLogger(XmlPretty.class);

    static XmlPretty instance;

    public XmlPretty() {

    }

    public static XmlPretty getInstance() {
        if (null == instance) {
            synchronized (JsonPretty.class) {
                if (instance == null) {
                    instance = new XmlPretty();
                }
            }
        }
        return instance;
    }

    @Override
    public String format(String xmlString) {
        Document document;
        try {
            DocumentBuilderFactory documentBuilderFactory = DocumentBuilderFactory.newInstance();
            DocumentBuilder documentBuilder = documentBuilderFactory.newDocumentBuilder();
            document = documentBuilder.parse(new InputSource(new StringReader(xmlString)));
        } catch (ParserConfigurationException | SAXException | IOException e) {
            _logger.error("Failed to parse XML for formatting", e);
            throw new IllegalArgumentException("Failed to parse XML for formatting", e);
        }
        return format(document);
    }

    public String format(Node node) {
        return XMLHelper.prettyPrintXML(node);
    }

    @Override
    public String formatln(String source) {
        return LINE_BREAK + format(source);
    }
}
