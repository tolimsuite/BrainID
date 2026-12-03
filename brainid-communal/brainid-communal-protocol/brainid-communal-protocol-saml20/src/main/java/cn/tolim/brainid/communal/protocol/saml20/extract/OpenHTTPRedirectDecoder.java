package cn.tolim.brainid.communal.protocol.saml20.extract;

import jakarta.servlet.http.HttpServletRequest;
import org.opensaml.common.binding.SAMLMessageContext;
import org.opensaml.saml2.binding.decoding.HTTPRedirectDeflateDecoder;
import org.opensaml.ws.message.decoder.MessageDecodingException;
import org.opensaml.ws.transport.InTransport;
import org.opensaml.xml.parse.ParserPool;
import org.opensaml.xml.util.DatatypeHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.web.util.UrlUtils;

public class OpenHTTPRedirectDecoder extends HTTPRedirectDeflateDecoder {
    private final Logger log = LoggerFactory.getLogger(OpenHTTPRedirectDecoder.class);

    private String receiverEndpoint;

    public OpenHTTPRedirectDecoder() {
        super();
    }

    public OpenHTTPRedirectDecoder(ParserPool pool) {
        super(pool);
    }

    @Override
    @SuppressWarnings("rawtypes")
    protected void checkEndpointURI(SAMLMessageContext messageContext) throws SecurityException, MessageDecodingException {

        log.debug("Checking SAML message intended destination endpoint against receiver endpoint");

        String messageDestination = DatatypeHelper
                .safeTrimOrNullString(getIntendedDestinationEndpointURI(messageContext));

        boolean bindingRequires = isIntendedDestinationEndpointURIRequired(messageContext);

        if (messageDestination == null) {
            if (bindingRequires) {
                log.error("SAML message intended destination endpoint URI required by binding was empty");
                throw new SecurityException(
                        "SAML message intended destination (required by binding) was not present");
            } else {
                log.debug("SAML message intended destination endpoint in message was empty, not required by binding, skipping");
                return;
            }
        }

        String receiverEndpoint = DatatypeHelper
                .safeTrimOrNullString(getActualReceiverEndpointURI(messageContext));

        log.debug("Intended message destination endpoint: {}", messageDestination);
        log.debug("Actual message receiver endpoint: {}", receiverEndpoint);

        // Keep the scheme consistent with the destination when comparing endpoints.
        if (messageDestination.indexOf("/") != -1
                && receiverEndpoint.indexOf("/") != -1) {
            if (!messageDestination.substring(0,
                            messageDestination.indexOf("/"))
                    .equalsIgnoreCase(
                            receiverEndpoint.substring(0,
                                    receiverEndpoint.indexOf("/")))) {
                receiverEndpoint = messageDestination.substring(0,
                        messageDestination.indexOf("/"))
                        + receiverEndpoint.substring(receiverEndpoint
                        .indexOf("/"));
            }
        }
        boolean matched = compareEndpointURIs(messageDestination,
                receiverEndpoint);
        if (!matched) {
            log.error(
                    "SAML message intended destination endpoint '{}' did not match the recipient endpoint '{}'",
                    messageDestination, receiverEndpoint);
            throw new SecurityException(
                    "SAML message intended destination endpoint did not match recipient endpoint");
        } else {
            log.debug("SAML message intended destination endpoint matched recipient endpoint");
        }
    }

    @Override
    @SuppressWarnings("rawtypes")
    protected String getActualReceiverEndpointURI(SAMLMessageContext messageContext) throws MessageDecodingException {
        InTransport inTransport = messageContext.getInboundMessageTransport();
        if (!(inTransport instanceof JakartaHttpServletRequestAdapter)) {
            throw new MessageDecodingException(
                    "Message context InTransport instance was an unsupported type");
        }
        HttpServletRequest httpRequest =
                ((JakartaHttpServletRequestAdapter) inTransport).getWrappedRequest();
        String requestUrl = UrlUtils.buildFullRequestUrl(httpRequest);
        if (requestUrl.indexOf("?") > -1) {
            return requestUrl.substring(0, requestUrl.indexOf("?"));
        } else {
            return requestUrl;
        }
    }

    public String getReceiverEndpoint() {
        return receiverEndpoint;
    }

    public void setReceiverEndpoint(String receiverEndpoint) {
        this.receiverEndpoint = receiverEndpoint;
    }
}
