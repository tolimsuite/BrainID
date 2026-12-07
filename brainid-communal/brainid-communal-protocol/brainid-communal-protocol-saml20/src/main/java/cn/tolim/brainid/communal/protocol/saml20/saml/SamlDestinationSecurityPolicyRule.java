package cn.tolim.brainid.communal.protocol.saml20.saml;

import cn.tolim.brainid.communal.protocol.saml20.extract.SamlHttpRequestContext;
import net.shibboleth.shared.component.ComponentInitializationException;
import net.shibboleth.shared.net.URIException;
import net.shibboleth.shared.net.impl.BasicURLComparator;
import net.shibboleth.shared.primitive.StringSupport;
import org.opensaml.messaging.MessageException;
import org.opensaml.messaging.context.MessageContext;
import org.opensaml.messaging.handler.MessageHandler;
import org.opensaml.messaging.handler.MessageHandlerException;
import org.opensaml.saml.common.binding.SAMLBindingSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SamlDestinationSecurityPolicyRule implements MessageHandler {

    private static final Logger logger =
            LoggerFactory.getLogger(SamlDestinationSecurityPolicyRule.class);

    private final BasicURLComparator comparator = new BasicURLComparator();

    @Override
    public void initialize() throws ComponentInitializationException {
    }

    @Override
    public boolean isInitialized() {
        return true;
    }

    @Override
    public void invoke(MessageContext messageContext) throws MessageHandlerException {
        SamlHttpRequestContext requestContext =
                messageContext.getSubcontext(SamlHttpRequestContext.class);
        if (requestContext == null) {
            throw new MessageHandlerException("Inbound message has no HTTP request context.");
        }

        logger.debug("Checking SAML message intended destination endpoint against receiver endpoint");

        String messageDestination;
        try {
            messageDestination = StringSupport.trimOrNull(
                    SAMLBindingSupport.getIntendedDestinationEndpointURI(messageContext));
        } catch (MessageException e) {
            throw new MessageHandlerException(
                    "Error obtaining message intended destination endpoint", e);
        }

        boolean bindingRequires =
                SAMLBindingSupport.isIntendedDestinationEndpointURIRequired(messageContext);

        if (messageDestination == null) {
            if (bindingRequires) {
                logger.error("SAML message intended destination endpoint URI required by binding was empty");
                throw new MessageHandlerException(
                        "SAML message intended destination (required by binding) was not present");
            }
            logger.debug("SAML message intended destination endpoint in message was empty, not required by binding, skipping");
            return;
        }

        String receiverEndpoint;
        try {
            receiverEndpoint = StringSupport.trimOrNull(
                    SAMLBindingSupport.getActualReceiverEndpointURI(
                            messageContext, requestContext.getRequest()));
        } catch (MessageException e) {
            throw new MessageHandlerException("Error obtaining message received endpoint", e);
        }
        if (receiverEndpoint != null && receiverEndpoint.indexOf("?") > -1) {
            receiverEndpoint = receiverEndpoint.substring(0, receiverEndpoint.indexOf("?"));
        }

        logger.debug("Intended message destination endpoint: {}", messageDestination);
        logger.debug("Actual message receiver endpoint: {}", receiverEndpoint);

        // Keep the scheme consistent with the destination when comparing endpoints.
        if (messageDestination.indexOf("/") != -1 && receiverEndpoint != null
                && receiverEndpoint.indexOf("/") != -1) {
            if (!messageDestination.substring(0, messageDestination.indexOf("/"))
                    .equalsIgnoreCase(receiverEndpoint.substring(0, receiverEndpoint.indexOf("/")))) {
                receiverEndpoint = messageDestination.substring(0, messageDestination.indexOf("/"))
                        + receiverEndpoint.substring(receiverEndpoint.indexOf("/"));
            }
        }

        boolean matched;
        try {
            matched = comparator.compare(messageDestination, receiverEndpoint);
        } catch (URIException e) {
            throw new MessageHandlerException("Error comparing endpoint URIs", e);
        }
        if (!matched) {
            logger.error("SAML message intended destination endpoint '{}' did not match the recipient endpoint '{}'",
                    messageDestination, receiverEndpoint);
            throw new MessageHandlerException(
                    "SAML message intended destination endpoint did not match recipient endpoint");
        }
        logger.debug("SAML message intended destination endpoint matched recipient endpoint");
    }
}