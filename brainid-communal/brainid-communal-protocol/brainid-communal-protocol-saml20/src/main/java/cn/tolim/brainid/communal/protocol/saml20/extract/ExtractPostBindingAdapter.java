package cn.tolim.brainid.communal.protocol.saml20.extract;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.protocol.saml20.saml.TrustResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.opensaml.common.binding.BasicSAMLMessageContext;
import org.opensaml.common.binding.SAMLMessageContext;
import org.opensaml.common.binding.decoding.SAMLMessageDecoder;
import org.opensaml.common.binding.security.IssueInstantRule;
import org.opensaml.common.binding.security.MessageReplayRule;
import org.opensaml.ws.message.decoder.MessageDecodingException;
import org.opensaml.ws.security.SecurityPolicyResolver;
import org.opensaml.xml.security.SecurityException;
import org.opensaml.xml.security.credential.CredentialResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;

public class ExtractPostBindingAdapter implements ExtractBindingAdapter, InitializingBean {
    static final String SAML_REQUEST_POST_PARAM_NAME = "SAMLRequest";
    static final String SAML_RESPONSE_POST_PARAM_NAME = "SAMLResponse";
    private static final Logger _logger = LoggerFactory.getLogger(ExtractPostBindingAdapter.class);
    protected SAMLMessageDecoder decoder;
    protected String issuingEntityName;
    protected SecurityPolicyResolver securityPolicyResolver;

    protected IssueInstantRule issueInstantRule;
    protected MessageReplayRule messageReplayRule;

    protected KeyStoreLoader keyStoreLoader;
    protected CredentialResolver credentialResolver;

    protected AppsSAML20Details saml20Detail;

    public ExtractPostBindingAdapter() {

    }

    public ExtractPostBindingAdapter(SAMLMessageDecoder decoder) {
        super();
        this.decoder = decoder;
    }

    public ExtractPostBindingAdapter(SAMLMessageDecoder decoder, String issuingEntityName) {
        super();
        this.decoder = decoder;
        this.issuingEntityName = issuingEntityName;
    }

    public ExtractPostBindingAdapter(SAMLMessageDecoder decoder, String issuingEntityName, SecurityPolicyResolver securityPolicyResolver) {
        super();
        this.decoder = decoder;
        this.issuingEntityName = issuingEntityName;

        this.securityPolicyResolver = securityPolicyResolver;
    }

    @Override
    @SuppressWarnings("rawtypes")
    public SAMLMessageContext extractSAMLMessageContext(HttpServletRequest request) throws MessageDecodingException, SecurityException {

        BasicSAMLMessageContext messageContext = new BasicSAMLMessageContext();

        messageContext.setInboundMessageTransport(new JakartaHttpServletRequestAdapter(request));

        messageContext.setSecurityPolicyResolver(securityPolicyResolver);

        decoder.decode(messageContext);
        _logger.debug("decode successed ");
        return messageContext;

    }

    @Override
    public String extractSAMLMessage(HttpServletRequest request) {

        if (StringUtils.isNotBlank(request.getParameter(SAML_REQUEST_POST_PARAM_NAME))) {
            return request.getParameter(SAML_REQUEST_POST_PARAM_NAME);
        } else {
            return request.getParameter(SAML_RESPONSE_POST_PARAM_NAME);
        }

    }

    @Override
    public void buildSecurityPolicyResolver(byte[] trustKeyStore, String keyStoreType) {
        String credentialAlias = saml20Detail == null
                ? keyStoreLoader.getAlias() : saml20Detail.getEntityId();
        TrustResolver trustResolver = new TrustResolver(
                trustKeyStore,
                keyStoreType,
                keyStoreLoader.getKeystorePassword(),
                credentialAlias,
                keyStoreLoader.getKeystorePassword(),
                issueInstantRule,
                messageReplayRule, "POST");
        credentialResolver = (CredentialResolver) trustResolver.getKeyStoreCredentialResolver();
        this.securityPolicyResolver = trustResolver.getStaticSecurityPolicyResolver();
    }

    @Override
    public void setSecurityPolicyResolver(
            SecurityPolicyResolver securityPolicyResolver) {
        this.securityPolicyResolver = securityPolicyResolver;
    }

    @Override
    public void afterPropertiesSet() throws Exception {

    }

    @Override
    public AppsSAML20Details getSaml20Detail() {
        return saml20Detail;
    }

    @Override
    public void setSaml20Detail(AppsSAML20Details saml20Detail) {
        this.saml20Detail = saml20Detail;
    }

    @Override
    public KeyStoreLoader getKeyStoreLoader() {
        return keyStoreLoader;
    }

    public void setKeyStoreLoader(KeyStoreLoader keyStoreLoader) {
        this.keyStoreLoader = keyStoreLoader;
    }

    @Override
    public CredentialResolver getCredentialResolver() {
        return this.credentialResolver;
    }

    public void setIssuingEntityName(String issuingEntityName) {
        this.issuingEntityName = issuingEntityName;
    }

    public void setIssueInstantRule(IssueInstantRule issueInstantRule) {
        this.issueInstantRule = issueInstantRule;
    }

    public void setMessageReplayRule(MessageReplayRule messageReplayRule) {
        this.messageReplayRule = messageReplayRule;
    }

}
