package cn.tolim.brainid.communal.protocol.saml20.binding;

import org.opensaml.common.SAMLObject;
import org.opensaml.common.binding.SAMLMessageContext;
import org.opensaml.saml2.binding.encoding.BaseSAML2MessageEncoder;
import org.opensaml.saml2.core.StatusResponseType;
import org.opensaml.ws.message.MessageContext;
import org.opensaml.ws.message.encoder.MessageEncodingException;
import org.opensaml.xml.XMLObject;
import org.opensaml.xml.util.Base64;
import org.opensaml.xml.util.XMLHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;

public class HTTPPostSignEncoder extends BaseSAML2MessageEncoder {
    private static final Logger log = LoggerFactory.getLogger(HTTPPostSignEncoder.class);

    @Override
    public String getBindingURI() {
        return "urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST";
    }

    @Override
    public boolean providesMessageConfidentiality(MessageContext messageContext) throws MessageEncodingException {
        return false;
    }

    @Override
    public boolean providesMessageIntegrity(MessageContext messageContext) throws MessageEncodingException {
        return false;
    }

    public String doSignEncode(MessageContext messageContext) throws MessageEncodingException {
        if (!(messageContext instanceof SAMLMessageContext samlMessageContext)) {
            throw new MessageEncodingException("Invalid message context type, this encoder only supports SAMLMessageContext");
        }
        SAMLObject outboundMessage = samlMessageContext.getOutboundSAMLMessage();
        if (outboundMessage == null) {
            throw new MessageEncodingException("No outbound SAML message contained in message context");
        }
        String endpointURL = getEndpointURL(samlMessageContext).buildURL();
        if (outboundMessage instanceof StatusResponseType statusResponse) {
            log.debug("Setting SAML response destination to {}", endpointURL);
            statusResponse.setDestination(endpointURL);
        }
        signMessage(samlMessageContext);
        samlMessageContext.setOutboundMessage((XMLObject) outboundMessage);
        return encodedMessage(samlMessageContext);
    }

    public String encodedMessage(SAMLMessageContext messageContext) throws MessageEncodingException {
        if (messageContext.getOutboundSAMLMessage().getDOM() == null) {
            marshallMessage(messageContext.getOutboundSAMLMessage());
        }
        String messageXML = XMLHelper.nodeToString(messageContext.getOutboundSAMLMessage().getDOM());
        return Base64.encodeBytes(messageXML.getBytes(StandardCharsets.UTF_8), Base64.DONT_BREAK_LINES);
    }

    @Override
    protected void doEncode(MessageContext messageContext) throws MessageEncodingException {
        throw new MessageEncodingException("HTTPPostSignEncoder only supports doSignEncode");
    }
}
