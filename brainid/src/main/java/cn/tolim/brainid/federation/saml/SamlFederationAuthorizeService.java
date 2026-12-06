package cn.tolim.brainid.federation.saml;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.protocol.saml20.consumer.AuthnRequestGenerator;
import cn.tolim.brainid.communal.protocol.saml20.saml.IDService;
import cn.tolim.brainid.communal.protocol.saml20.saml.TimeService;
import org.opensaml.common.binding.BasicSAMLMessageContext;
import org.opensaml.common.xml.SAMLConstants;
import org.opensaml.saml2.core.AuthnRequest;
import org.opensaml.saml2.core.NameID;
import org.opensaml.saml2.core.NameIDPolicy;
import org.opensaml.saml2.core.Response;
import org.opensaml.saml2.core.impl.NameIDPolicyBuilder;
import org.opensaml.ws.message.encoder.MessageEncodingException;
import org.springframework.stereotype.Service;

@Service
public class SamlFederationAuthorizeService {

    static final int REQUEST_TTL_SECONDS = 300;

    private static final int MAX_RELAY_STATE_LENGTH = 512;

    private final UpstreamSamlIdpRepository idpRepository;
    private final SamlFederationRequestStore requestStore;
    private final SamlFederationProtocol protocol;

    public SamlFederationAuthorizeService(UpstreamSamlIdpRepository idpRepository,
                                          SamlFederationRequestStore requestStore,
                                          SamlFederationProtocol protocol) {
        this.idpRepository = idpRepository;
        this.requestStore = requestStore;
        this.protocol = protocol;
    }

    public String authorize(String idpId, String baseUrl, String relayState) {
        UpstreamSamlIdp idp = idpRepository.findEnabled(idpId);
        if (idp == null) {
            throw new ValidationException("SAML_FEDERATION_IDP_UNAVAILABLE",
                    "The federation identity provider is not available");
        }
        String spEntityId = SamlFederationProtocol.spEntityId(baseUrl, idpId);
        String acsUrl = SamlFederationProtocol.acsUrl(baseUrl, idpId);
        AuthnRequest authnRequest = new AuthnRequestGenerator(spEntityId,
                new TimeService(), new IDService()).generateAuthnRequest(idp.oauthUrl(), acsUrl);
        authnRequest.setProtocolBinding(SAMLConstants.SAML2_POST_BINDING_URI);
        authnRequest.setNameIDPolicy(nameIdPolicy(idp));
        String location = encode(authnRequest, spEntityId, idp.oauthUrl());
        requestStore.save(new SamlFederationRequest(authnRequest.getID(), idpId,
                spEntityId, acsUrl, relayState(relayState)), REQUEST_TTL_SECONDS);
        return location;
    }

    private String encode(AuthnRequest authnRequest, String spEntityId, String oauthUrl) {
        BasicSAMLMessageContext<Response, AuthnRequest, NameID> messageContext =
                new BasicSAMLMessageContext<>();
        messageContext.setOutboundSAMLMessage(authnRequest);
        messageContext.setOutboundMessageIssuer(spEntityId);
        try {
            return protocol.redirectEncoder().encode(messageContext, oauthUrl);
        } catch (MessageEncodingException exception) {
            throw new IllegalStateException(
                    "The SAML authorization request could not be encoded", exception);
        }
    }

    private static NameIDPolicy nameIdPolicy(UpstreamSamlIdp idp) {
        NameIDPolicy policy = new NameIDPolicyBuilder().buildObject();
        policy.setFormat(idp.nameIdFormat());
        policy.setAllowCreate(idp.jitEnabled());
        return policy;
    }

    private static String relayState(String relayState) {
        if (relayState == null || relayState.isBlank()) {
            return null;
        }
        String trimmed = relayState.trim();
        if (trimmed.length() > MAX_RELAY_STATE_LENGTH
                || !trimmed.startsWith("/")
                || trimmed.startsWith("//")
                || trimmed.indexOf('\r') >= 0
                || trimmed.indexOf('\n') >= 0) {
            throw new ValidationException("SAML_FEDERATION_RELAY_STATE_INVALID",
                    "The relay state must be a relative path");
        }
        return trimmed;
    }
}