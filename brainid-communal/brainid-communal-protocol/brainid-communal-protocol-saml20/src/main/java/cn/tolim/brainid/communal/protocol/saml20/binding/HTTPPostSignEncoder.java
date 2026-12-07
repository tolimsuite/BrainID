package cn.tolim.brainid.communal.protocol.saml20.binding;

import cn.tolim.brainid.communal.protocol.saml20.saml.XmlSigningSupport;
import net.shibboleth.shared.codec.Base64Support;
import net.shibboleth.shared.codec.EncodingException;
import net.shibboleth.shared.xml.SerializeSupport;
import org.opensaml.messaging.context.MessageContext;
import org.opensaml.messaging.encoder.MessageEncodingException;
import org.opensaml.saml.common.SAMLObject;
import org.opensaml.saml.common.SignableSAMLObject;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.binding.encoding.impl.BaseSAML2MessageEncoder;
import org.opensaml.saml.saml2.core.StatusResponseType;
import org.opensaml.security.SecurityException;
import org.opensaml.security.credential.Credential;
import org.opensaml.xmlsec.signature.support.SignatureConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Element;

import java.nio.charset.StandardCharsets;

public class HTTPPostSignEncoder extends BaseSAML2MessageEncoder {
    private static final Logger log = LoggerFactory.getLogger(HTTPPostSignEncoder.class);

    private Credential signingCredential;

    @Override
    public String getBindingURI() {
        return SAMLConstants.SAML2_POST_BINDING_URI;
    }

    public void setSigningCredential(Credential signingCredential) {
        this.signingCredential = signingCredential;
    }

    public String doSignEncode(MessageContext messageContext) throws MessageEncodingException {
        if (messageContext == null) {
            throw new MessageEncodingException("Invalid message context");
        }
        SAMLObject outboundMessage = (SAMLObject) messageContext.getMessage();
        if (outboundMessage == null) {
            throw new MessageEncodingException("No outbound SAML message contained in message context");
        }
        String endpointURL = getEndpointURL(messageContext).toString();
        if (outboundMessage instanceof StatusResponseType statusResponse) {
            log.debug("Setting SAML response destination to {}", endpointURL);
            statusResponse.setDestination(endpointURL);
        }
        signMessage(outboundMessage);
        Element messageDom = marshallMessage(outboundMessage);
        try {
            return Base64Support.encode(
                    SerializeSupport.nodeToString(messageDom).getBytes(StandardCharsets.UTF_8),
                    Base64Support.UNCHUNKED);
        } catch (EncodingException e) {
            throw new MessageEncodingException("Unable to Base64 encode SAML message", e);
        }
    }

    private void signMessage(SAMLObject outboundMessage) throws MessageEncodingException {
        if (signingCredential == null) {
            return;
        }
        if (!(outboundMessage instanceof SignableSAMLObject signableMessage)) {
            throw new MessageEncodingException("Outbound SAML message is not signable");
        }
        try {
            XmlSigningSupport.sign(signableMessage, signingCredential,
                    SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256,
                    SignatureConstants.ALGO_ID_DIGEST_SHA256);
        } catch (SecurityException e) {
            throw new MessageEncodingException("Unable to sign the SAML message", e);
        }
    }

    @Override
    protected void doEncode() throws MessageEncodingException {
        throw new MessageEncodingException("HTTPPostSignEncoder only supports doSignEncode");
    }
}