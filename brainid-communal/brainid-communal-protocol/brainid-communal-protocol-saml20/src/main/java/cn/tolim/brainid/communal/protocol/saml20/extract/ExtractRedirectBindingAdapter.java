package cn.tolim.brainid.communal.protocol.saml20.extract;

import cn.tolim.brainid.communal.protocol.saml20.saml.SecurityPolicyDelegate;
import cn.tolim.brainid.communal.protocol.saml20.saml.TrustResolver;
import net.shibboleth.shared.xml.ParserPool;
import org.opensaml.messaging.decoder.servlet.BaseHttpServletRequestXMLMessageDecoder;
import org.opensaml.saml.saml2.binding.decoding.impl.HTTPRedirectDeflateDecoder;
import org.opensaml.security.credential.CredentialResolver;

public class ExtractRedirectBindingAdapter extends ExtractPostBindingAdapter {

    public ExtractRedirectBindingAdapter(ParserPool parserPool) {
        super(parserPool);
    }

    public ExtractRedirectBindingAdapter(ParserPool parserPool,
                                         SecurityPolicyDelegate securityPolicyResolver) {
        super(parserPool, securityPolicyResolver);
    }

    @Override
    protected BaseHttpServletRequestXMLMessageDecoder newDecoder() {
        return new HTTPRedirectDeflateDecoder();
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
                replayHandler,
                "Redirect");
        credentialResolver = trustResolver.getKeyStoreCredentialResolver();
        this.securityPolicyResolver = trustResolver.getStaticSecurityPolicyResolver();
    }

}