package cn.tolim.brainid.communal.protocol.saml20.saml;

import cn.tolim.brainid.communal.protocol.saml20.extract.JakartaHttpServletRequestAdapter;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.opensaml.common.binding.SAMLMessageContext;
import org.opensaml.ws.message.MessageContext;
import org.opensaml.ws.security.SecurityPolicyException;
import org.opensaml.ws.security.SecurityPolicyRule;
import org.opensaml.ws.transport.http.HTTPTransportUtils;
import org.opensaml.xml.security.CriteriaSet;
import org.opensaml.xml.security.SecurityException;
import org.opensaml.xml.security.credential.UsageType;
import org.opensaml.xml.security.criteria.EntityIDCriteria;
import org.opensaml.xml.security.criteria.UsageCriteria;
import org.opensaml.xml.signature.SignatureTrustEngine;
import org.opensaml.xml.util.Base64;

import java.nio.charset.StandardCharsets;

public final class RedirectSignatureSecurityPolicyRule implements SecurityPolicyRule {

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
    @SuppressWarnings("rawtypes")
    public void evaluate(MessageContext messageContext) throws SecurityPolicyException {
        if (!(messageContext instanceof SAMLMessageContext samlContext)) {
            throw new SecurityPolicyException("Inbound message is not a SAML message context.");
        }
        if (!(samlContext.getInboundMessageTransport() instanceof JakartaHttpServletRequestAdapter transport)) {
            throw new SecurityPolicyException("Inbound message transport is not a Jakarta HTTP request.");
        }

        HttpServletRequest request = transport.getWrappedRequest();
        if (!"GET".equalsIgnoreCase(request.getMethod())) {
            throw new SecurityPolicyException("SAML redirect signature requires a GET request.");
        }

        String queryString = request.getQueryString();
        String signature = request.getParameter(SIGNATURE);
        String signatureAlgorithm = request.getParameter(SIGNATURE_ALGORITHM);
        if (StringUtils.isAnyBlank(queryString, signature, signatureAlgorithm)) {
            throw new SecurityPolicyException("SAML redirect message is not signed.");
        }
        String algorithmUri;
        try {
            algorithmUri = SignatureAlgorithmPolicy.redirectSignatureAlgorithmUri(signatureAlgorithm);
        } catch (IllegalArgumentException e) {
            throw new SecurityPolicyException("SAML redirect signature algorithm is not allowed.", e);
        }

        String signedContent = signedContent(queryString);
        byte[] signatureBytes = Base64.decode(signature);
        if (signatureBytes == null) {
            throw new SecurityPolicyException("SAML redirect signature is not valid base64.");
        }
        if (StringUtils.isBlank(samlContext.getInboundMessageIssuer())) {
            throw new SecurityPolicyException("SAML redirect message issuer is missing.");
        }

        CriteriaSet criteriaSet = new CriteriaSet();
        criteriaSet.add(new EntityIDCriteria(samlContext.getInboundMessageIssuer()));
        criteriaSet.add(new UsageCriteria(UsageType.SIGNING));
        try {
            if (!trustEngine.validate(signatureBytes,
                    signedContent.getBytes(StandardCharsets.UTF_8),
                    algorithmUri, criteriaSet, null)) {
                throw new SecurityPolicyException("SAML redirect signature is invalid.");
            }
        } catch (SecurityException e) {
            throw new SecurityPolicyException("SAML redirect signature could not be verified.", e);
        }
        samlContext.setInboundSAMLMessageAuthenticated(true);
    }

    private String signedContent(String queryString) throws SecurityPolicyException {
        String samlRequest = HTTPTransportUtils.getRawQueryStringParameter(queryString, SAML_REQUEST);
        String samlResponse = HTTPTransportUtils.getRawQueryStringParameter(queryString, SAML_RESPONSE);
        if ((samlRequest == null) == (samlResponse == null)) {
            throw new SecurityPolicyException(
                    "SAML redirect message must contain exactly one SAMLRequest or SAMLResponse.");
        }
        String signedContent = samlRequest != null ? samlRequest : samlResponse;
        String relayState = HTTPTransportUtils.getRawQueryStringParameter(queryString, RELAY_STATE);
        if (relayState != null) {
            signedContent = signedContent + "&" + relayState;
        }
        String signatureAlgorithm = HTTPTransportUtils.getRawQueryStringParameter(
                queryString, SIGNATURE_ALGORITHM);
        if (signatureAlgorithm == null) {
            throw new SecurityPolicyException("SAML redirect signature algorithm is missing.");
        }
        return signedContent + "&" + signatureAlgorithm;
    }
}
