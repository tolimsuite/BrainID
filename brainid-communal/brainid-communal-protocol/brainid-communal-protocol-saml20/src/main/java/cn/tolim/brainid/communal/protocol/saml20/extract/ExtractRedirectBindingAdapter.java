package cn.tolim.brainid.communal.protocol.saml20.extract;

import cn.tolim.brainid.communal.protocol.saml20.saml.TrustResolver;
import org.opensaml.common.binding.decoding.SAMLMessageDecoder;
import org.opensaml.ws.security.SecurityPolicyResolver;
import org.opensaml.xml.security.credential.CredentialResolver;

public class ExtractRedirectBindingAdapter extends ExtractPostBindingAdapter {

    public ExtractRedirectBindingAdapter(SAMLMessageDecoder decoder) {
        this.decoder = decoder;
    }

    public ExtractRedirectBindingAdapter(SAMLMessageDecoder decoder, String issuingEntityName) {
        this.decoder = decoder;
        this.issuingEntityName = issuingEntityName;
    }

    public ExtractRedirectBindingAdapter(SAMLMessageDecoder decoder, String issuingEntityName, SecurityPolicyResolver securityPolicyResolver) {
        this.decoder = decoder;
        this.issuingEntityName = issuingEntityName;

        this.securityPolicyResolver = securityPolicyResolver;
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
                messageReplayRule,
                "Redirect");
        credentialResolver = (CredentialResolver) trustResolver.getKeyStoreCredentialResolver();
        this.securityPolicyResolver = trustResolver.getStaticSecurityPolicyResolver();
    }

}
