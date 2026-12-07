package cn.tolim.brainid.communal.protocol.saml20.saml;

import cn.tolim.brainid.communal.protocol.saml20.extract.SamlHttpRequestContext;
import jakarta.servlet.http.HttpServletRequest;
import net.shibboleth.shared.component.ComponentInitializationException;
import net.shibboleth.shared.resolver.CriteriaSet;
import org.apache.commons.lang3.StringUtils;
import org.opensaml.core.criterion.EntityIdCriterion;
import org.opensaml.messaging.context.MessageContext;
import org.opensaml.messaging.handler.MessageHandler;
import org.opensaml.messaging.handler.MessageHandlerException;
import org.opensaml.saml.common.messaging.context.SAMLPeerEntityContext;
import org.opensaml.security.SecurityException;
import org.opensaml.security.credential.UsageType;
import org.opensaml.security.criteria.UsageCriterion;
import org.opensaml.xmlsec.signature.support.SignatureTrustEngine;

import java.nio.charset.StandardCharsets;

public final class RedirectSignatureSecurityPolicyRule implements MessageHandler {

    private static final String SAML_REQUEST = "SAMLRequest";
    private static final String SAML_RESPONSE = "SAMLResponse";
    private static final String SIGNATURE = "Signature";
    private static final String SIGNATURE_ALGORITHM = "SigAlg";
    private static final String RELAY_STATE = "RelayState";

    private final SignatureTrustEngine trustEngine;

    public RedirectSignatureSecurityPolicyRule(SignatureTrustEngine trustEngine) {
        this.trustEngine = trustEngine;
    }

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
        HttpServletRequest request = requestContext.getRequest();
        if (!"GET".equalsIgnoreCase(request.getMethod())) {
            throw new MessageHandlerException("SAML redirect signature requires a GET request.");
        }

        String queryString = request.getQueryString();
        String signature = request.getParameter(SIGNATURE);
        String signatureAlgorithm = request.getParameter(SIGNATURE_ALGORITHM);
        if (StringUtils.isAnyBlank(queryString, signature, signatureAlgorithm)) {
            throw new MessageHandlerException("SAML redirect message is not signed.");
        }
        String algorithmUri;
        try {
            algorithmUri = SignatureAlgorithmPolicy.redirectSignatureAlgorithmUri(signatureAlgorithm);
        } catch (IllegalArgumentException e) {
            throw new MessageHandlerException("SAML redirect signature algorithm is not allowed.", e);
        }

        String signedContent = signedContent(queryString);
        byte[] signatureBytes;
        try {
            signatureBytes = java.util.Base64.getDecoder().decode(signature);
        } catch (IllegalArgumentException e) {
            throw new MessageHandlerException("SAML redirect signature is not valid base64.", e);
        }
        SAMLPeerEntityContext peerContext =
                messageContext.ensureSubcontext(SAMLPeerEntityContext.class);
        String issuer = peerContext.getEntityId();
        if (StringUtils.isBlank(issuer)) {
            throw new MessageHandlerException("SAML redirect message issuer is missing.");
        }

        CriteriaSet criteriaSet = new CriteriaSet();
        criteriaSet.add(new EntityIdCriterion(issuer));
        criteriaSet.add(new UsageCriterion(UsageType.SIGNING));
        try {
            if (!trustEngine.validate(signatureBytes,
                    signedContent.getBytes(StandardCharsets.UTF_8),
                    algorithmUri, criteriaSet, null)) {
                throw new MessageHandlerException("SAML redirect signature is invalid.");
            }
        } catch (SecurityException e) {
            throw new MessageHandlerException("SAML redirect signature could not be verified.", e);
        }
        peerContext.setAuthenticated(true);
    }

    private String signedContent(String queryString) throws MessageHandlerException {
        String samlRequest = rawQueryStringParameter(queryString, SAML_REQUEST);
        String samlResponse = rawQueryStringParameter(queryString, SAML_RESPONSE);
        if ((samlRequest == null) == (samlResponse == null)) {
            throw new MessageHandlerException(
                    "SAML redirect message must contain exactly one SAMLRequest or SAMLResponse.");
        }
        String signedContent = samlRequest != null ? samlRequest : samlResponse;
        String relayState = rawQueryStringParameter(queryString, RELAY_STATE);
        if (relayState != null) {
            signedContent = signedContent + "&" + relayState;
        }
        String signatureAlgorithm = rawQueryStringParameter(queryString, SIGNATURE_ALGORITHM);
        if (signatureAlgorithm == null) {
            throw new MessageHandlerException("SAML redirect signature algorithm is missing.");
        }
        return signedContent + "&" + signatureAlgorithm;
    }

    private static String rawQueryStringParameter(String queryString, String name) {
        String[] parameters = queryString.split("&");
        for (String parameter : parameters) {
            int separator = parameter.indexOf('=');
            String parameterName = separator < 0 ? parameter : parameter.substring(0, separator);
            if (name.equals(parameterName)) {
                return parameter;
            }
        }
        return null;
    }
}