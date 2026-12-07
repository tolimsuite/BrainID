package cn.tolim.brainid.communal.protocol.saml20.extract;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.protocol.saml20.saml.SamlDestinationSecurityPolicyRule;
import cn.tolim.brainid.communal.protocol.saml20.saml.SecurityPolicyDelegate;
import cn.tolim.brainid.communal.protocol.saml20.saml.TrustResolver;
import jakarta.servlet.http.HttpServletRequest;
import net.shibboleth.shared.component.ComponentInitializationException;
import net.shibboleth.shared.xml.ParserPool;
import org.apache.commons.lang3.StringUtils;
import org.opensaml.messaging.context.MessageContext;
import org.opensaml.messaging.decoder.MessageDecodingException;
import org.opensaml.messaging.decoder.servlet.BaseHttpServletRequestXMLMessageDecoder;
import org.opensaml.messaging.handler.MessageHandlerException;
import org.opensaml.saml.common.binding.security.impl.MessageLifetimeSecurityHandler;
import org.opensaml.saml.common.binding.security.impl.MessageReplaySecurityHandler;
import org.opensaml.saml.saml2.binding.decoding.impl.HTTPPostDecoder;
import org.opensaml.security.SecurityException;
import org.opensaml.security.credential.CredentialResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ExtractPostBindingAdapter implements ExtractBindingAdapter {
    static final String SAML_REQUEST_POST_PARAM_NAME = "SAMLRequest";
    static final String SAML_RESPONSE_POST_PARAM_NAME = "SAMLResponse";
    private static final Logger _logger = LoggerFactory.getLogger(ExtractPostBindingAdapter.class);

    private final SamlDestinationSecurityPolicyRule destinationRule =
            new SamlDestinationSecurityPolicyRule();

    protected ParserPool parserPool;
    protected SecurityPolicyDelegate securityPolicyResolver;

    protected MessageLifetimeSecurityHandler issueInstantHandler;
    protected MessageReplaySecurityHandler replayHandler;

    protected KeyStoreLoader keyStoreLoader;
    protected CredentialResolver credentialResolver;

    protected AppsSAML20Details saml20Detail;

    public ExtractPostBindingAdapter(ParserPool parserPool) {
        super();
        this.parserPool = parserPool;
    }

    public ExtractPostBindingAdapter(ParserPool parserPool, SecurityPolicyDelegate securityPolicyResolver) {
        super();
        this.parserPool = parserPool;
        this.securityPolicyResolver = securityPolicyResolver;
    }

    @Override
    public MessageContext extractSAMLMessageContext(HttpServletRequest request)
            throws MessageDecodingException, SecurityException {
        BaseHttpServletRequestXMLMessageDecoder decoder = newDecoder();
        decoder.setHttpServletRequestSupplier(() -> request);
        decoder.setParserPool(parserPool);
        try {
            decoder.initialize();
        } catch (ComponentInitializationException e) {
            throw new MessageDecodingException("Unable to initialize the SAML message decoder", e);
        }
        decoder.decode();
        MessageContext messageContext = decoder.getMessageContext();
        if (messageContext == null) {
            throw new MessageDecodingException("SAML message decoder produced no message context");
        }
        messageContext.addSubcontext(new SamlHttpRequestContext(request), true);
        _logger.debug("decode successed ");

        try {
            destinationRule.invoke(messageContext);
            if (securityPolicyResolver != null) {
                securityPolicyResolver.invoke(messageContext);
            }
        } catch (MessageHandlerException e) {
            throw new SecurityException("SAML message security policy rejected the message", e);
        }
        return messageContext;
    }

    protected BaseHttpServletRequestXMLMessageDecoder newDecoder() {
        return new HTTPPostDecoder();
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
                issueInstantHandler,
                replayHandler, "POST");
        credentialResolver = trustResolver.getKeyStoreCredentialResolver();
        this.securityPolicyResolver = trustResolver.getStaticSecurityPolicyResolver();
    }

    @Override
    public void setSecurityPolicyResolver(
            SecurityPolicyDelegate securityPolicyResolver) {
        this.securityPolicyResolver = securityPolicyResolver;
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

    public void setIssueInstantHandler(MessageLifetimeSecurityHandler issueInstantHandler) {
        this.issueInstantHandler = issueInstantHandler;
    }

    public void setReplayHandler(MessageReplaySecurityHandler replayHandler) {
        this.replayHandler = replayHandler;
    }

}