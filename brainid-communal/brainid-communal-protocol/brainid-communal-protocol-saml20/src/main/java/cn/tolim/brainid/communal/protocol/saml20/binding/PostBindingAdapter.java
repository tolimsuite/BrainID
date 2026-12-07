package cn.tolim.brainid.communal.protocol.saml20.binding;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.protocol.saml20.extract.ExtractBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.saml.AuthnRequestInfo;
import cn.tolim.brainid.communal.protocol.saml20.saml.SecurityPolicyDelegate;
import cn.tolim.brainid.communal.protocol.saml20.saml.TrustResolver;
import net.shibboleth.shared.resolver.CriteriaSet;
import net.shibboleth.shared.resolver.ResolverException;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Validate;
import org.opensaml.core.criterion.EntityIdCriterion;
import org.opensaml.messaging.context.MessageContext;
import org.opensaml.messaging.encoder.MessageEncodingException;
import org.opensaml.saml.common.SignableSAMLObject;
import org.opensaml.saml.common.binding.SAMLBindingSupport;
import org.opensaml.saml.common.messaging.context.SAMLEndpointContext;
import org.opensaml.saml.common.messaging.context.SAMLPeerEntityContext;
import org.opensaml.saml.common.messaging.context.SAMLSelfEntityContext;
import org.opensaml.saml.saml2.metadata.Endpoint;
import org.opensaml.security.credential.Credential;
import org.opensaml.security.credential.CredentialResolver;
import org.opensaml.security.credential.UsageType;
import org.opensaml.security.criteria.UsageCriterion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.ModelAndView;

public class PostBindingAdapter implements BindingAdapter {
    static final String SAML_ACTION = "action";
    static final String SAML_RELAYSTATE = "RelayState";
    static final String SAML_RESPONSE = "SAMLResponse";
    private static final Logger logger = LoggerFactory.getLogger(PostBindingAdapter.class);
    protected HTTPPostSignEncoder encoder = new HTTPPostSignEncoder();
    protected String issuerEntityName;

    protected CredentialResolver credentialResolver;
    protected Credential signingCredential;
    protected Credential spSigningCredential;
    protected SecurityPolicyDelegate securityPolicyResolver;

    protected ExtractBindingAdapter extractBindingAdapter;

    protected AuthnRequestInfo authnRequestInfo;

    protected String relayState;

    public PostBindingAdapter() {
        super();
    }

    public PostBindingAdapter(String issuerEntityName, SecurityPolicyDelegate securityPolicyResolver) {
        super();
        this.issuerEntityName = issuerEntityName;

        this.securityPolicyResolver = securityPolicyResolver;
    }

    @Override
    public ModelAndView sendSAMLMessage(SignableSAMLObject samlMessage, Endpoint endpoint) throws MessageEncodingException {
        ModelAndView modelAndView = new ModelAndView("saml/saml2-post-binding");
        MessageContext messageContext = new MessageContext();

        if (relayState != null) {
            SAMLBindingSupport.setRelayState(messageContext, relayState);
        }

        messageContext.ensureSubcontext(SAMLPeerEntityContext.class)
                .ensureSubcontext(SAMLEndpointContext.class)
                .setEndpoint(endpoint);
        messageContext.setMessage(samlMessage);
        messageContext.ensureSubcontext(SAMLSelfEntityContext.class).setEntityId(issuerEntityName);

        modelAndView.addObject(SAML_ACTION, endpoint.getLocation());

        encoder.setSigningCredential(signingCredential);
        String encodeSAMLResponse = encoder.doSignEncode(messageContext);
        logger.debug("encode SAMLResponse {}", encodeSAMLResponse);
        modelAndView.addObject(SAML_RESPONSE, encodeSAMLResponse);

        if (StringUtils.isNotBlank(SAMLBindingSupport.getRelayState(messageContext))) {
            modelAndView.addObject(SAML_RELAYSTATE, SAMLBindingSupport.getRelayState(messageContext));
        }
        return modelAndView;
    }

    public void buildCredentialResolver(CredentialResolver credentialResolver) throws Exception {
        this.credentialResolver = credentialResolver;
        CriteriaSet criteriaSet = new CriteriaSet();
        criteriaSet.add(new EntityIdCriterion(getKeyStoreLoader().getAlias()));
        criteriaSet.add(new UsageCriterion(UsageType.SIGNING));

        try {
            signingCredential = credentialResolver.resolveSingle(criteriaSet);
        } catch (ResolverException e) {
            logger.error("Credential Resolver error . ", e);
            throw new Exception(e);
        }
        Validate.notNull(signingCredential);
    }

    public Credential buildSPSigningCredential() throws Exception {
        TrustResolver trustResolver = new TrustResolver();
        CredentialResolver credentialResolver = trustResolver.buildKeyStoreCredentialResolver(
                getSaml20Details().getKeyStore(),
                getKeyStoreLoader().getKeystoreType(),
                getKeyStoreLoader().getKeystorePassword(),
                getSaml20Details().getEntityId(),
                getKeyStoreLoader().getKeystorePassword());

        CriteriaSet criteriaSet = new CriteriaSet();
        criteriaSet.add(new EntityIdCriterion(getSaml20Details().getEntityId()));
        criteriaSet.add(new UsageCriterion(UsageType.ENCRYPTION));

        try {
            spSigningCredential = credentialResolver.resolveSingle(criteriaSet);
        } catch (ResolverException e) {
            logger.error("Credential Resolver error . ", e);
            throw new Exception(e);
        }
        Validate.notNull(spSigningCredential);

        return spSigningCredential;
    }

    @Override
    public void setSecurityPolicyResolver(
            SecurityPolicyDelegate securityPolicyResolver) {
        this.securityPolicyResolver = securityPolicyResolver;
    }

    public void setIssuerEntityName(String issuerEntityName) {
        this.issuerEntityName = issuerEntityName;
    }

    public KeyStoreLoader getKeyStoreLoader() {
        return extractBindingAdapter.getKeyStoreLoader();
    }

    @Override
    public Credential getSigningCredential() {
        return signingCredential;
    }

    public void setSigningCredential(Credential signingCredential) {
        this.signingCredential = signingCredential;
    }

    @Override
    public Credential getSpSigningCredential() {
        return spSigningCredential;
    }

    public void setSpSigningCredential(Credential spSigningCredential) {
        this.spSigningCredential = spSigningCredential;
    }

    @Override
    public AuthnRequestInfo getAuthnRequestInfo() {
        return authnRequestInfo;
    }

    @Override
    public void setAuthnRequestInfo(AuthnRequestInfo authnRequestInfo) {
        this.authnRequestInfo = authnRequestInfo;
    }

    @Override
    public void setRelayState(String relayState) {
        this.relayState = relayState;
    }

    @Override
    public void setExtractBindingAdapter(
            ExtractBindingAdapter extractBindingAdapter) {
        this.extractBindingAdapter = extractBindingAdapter;
        this.credentialResolver = extractBindingAdapter.getCredentialResolver();
        try {
            buildCredentialResolver(extractBindingAdapter.getCredentialResolver());
        } catch (Exception e) {
            logger.error("Unable to build SAML credential resolver", e);
            throw new IllegalStateException("Unable to build SAML credential resolver", e);
        }

    }

    @Override
    public AppsSAML20Details getSaml20Details() {
        return extractBindingAdapter.getSaml20Detail();
    }
}