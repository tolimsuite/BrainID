package cn.tolim.brainid.communal.protocol.saml20.saml;

import org.opensaml.core.criterion.EntityIdCriterion;
import org.opensaml.messaging.context.MessageContext;
import org.opensaml.messaging.handler.MessageHandler;
import org.opensaml.messaging.handler.MessageHandlerException;
import org.opensaml.saml.common.SignableSAMLObject;
import org.opensaml.saml.common.messaging.context.SAMLPeerEntityContext;
import org.opensaml.saml.security.impl.SAMLSignatureProfileValidator;
import org.opensaml.security.SecurityException;
import org.opensaml.security.credential.CredentialResolver;
import org.opensaml.security.credential.UsageType;
import org.opensaml.security.criteria.UsageCriterion;
import org.opensaml.xmlsec.config.impl.DefaultSecurityConfigurationBootstrap;
import org.opensaml.xmlsec.keyinfo.KeyInfoCredentialResolver;
import org.opensaml.xmlsec.signature.support.SignatureException;
import org.opensaml.xmlsec.signature.support.SignatureTrustEngine;
import org.opensaml.xmlsec.signature.support.impl.ExplicitKeySignatureTrustEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.shibboleth.shared.component.ComponentInitializationException;
import net.shibboleth.shared.resolver.CriteriaSet;

public class SignatureSecurityPolicyRule implements MessageHandler {

    private static final Logger logger = LoggerFactory.getLogger(SignatureSecurityPolicyRule.class);

    private final CredentialResolver credentialResolver;
    private final SAMLSignatureProfileValidator samlSignatureProfileValidator;
    private SignatureTrustEngine trustEngine;

    public SignatureSecurityPolicyRule(CredentialResolver credentialResolver,
                                       SAMLSignatureProfileValidator samlSignatureProfileValidator) {
        super();
        this.credentialResolver = credentialResolver;
        this.samlSignatureProfileValidator = samlSignatureProfileValidator;
        loadTrustEngine();
    }

    @Override
    public void initialize() throws ComponentInitializationException {
    }

    @Override
    public boolean isInitialized() {
        return true;
    }

    public final void loadTrustEngine() {
        KeyInfoCredentialResolver keyInfoCredResolver =
                DefaultSecurityConfigurationBootstrap.buildBasicInlineKeyInfoCredentialResolver();
        trustEngine = new ExplicitKeySignatureTrustEngine(credentialResolver, keyInfoCredResolver);
    }

    @Override
    public void invoke(MessageContext messageContext) throws MessageHandlerException {
        logger.debug("evaluating signature of {}", messageContext);

        if (!(messageContext.getMessage() instanceof SignableSAMLObject samlMessage)) {
            throw new MessageHandlerException("Inbound Message is not a SignableSAMLObject");
        }

        if (!samlMessage.isSigned()) {
            logger.debug("evaluating signature POST NEED Signed,but some is not.");
            throw new MessageHandlerException("InboundMessage was not signed.");
        }

        try {
            SignatureAlgorithmPolicy.validateInboundSignature(samlMessage.getSignature());
            checkSignatureProfile(samlMessage);
            checkMessageSignature(messageContext, samlMessage);
        } catch (SecurityException e) {
            throw new MessageHandlerException(e.getMessage(), e);
        }

        messageContext.ensureSubcontext(SAMLPeerEntityContext.class).setAuthenticated(true);
    }

    private void checkMessageSignature(MessageContext messageContext, SignableSAMLObject samlMessage)
            throws SecurityException {
        SAMLPeerEntityContext peerContext =
                messageContext.ensureSubcontext(SAMLPeerEntityContext.class);
        String issuer = peerContext.getEntityId();
        logger.debug("Inbound issuer is {}", issuer);
        CriteriaSet criteriaSet = new CriteriaSet();
        criteriaSet.add(new EntityIdCriterion(issuer));
        criteriaSet.add(new UsageCriterion(UsageType.SIGNING));

        try {
            if (!trustEngine.validate(samlMessage.getSignature(), criteriaSet)) {
                throw new SecurityException(
                        "Signature was either invalid or signing key could not be established as trusted");
            }
        } catch (SecurityException se) {
            throw new SecurityException("Error evaluating the signature", se);
        }
    }

    private void checkSignatureProfile(SignableSAMLObject samlMessage) throws SecurityException {
        try {
            samlSignatureProfileValidator.validate(samlMessage.getSignature());
        } catch (SignatureException se) {
            throw new SecurityException("Signature did not conform to SAML Signature profile", se);
        }
    }

    SignatureTrustEngine getTrustEngine() {
        return trustEngine;
    }
}