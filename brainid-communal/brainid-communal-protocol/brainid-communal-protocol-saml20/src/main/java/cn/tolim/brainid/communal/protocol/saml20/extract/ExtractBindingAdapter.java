package cn.tolim.brainid.communal.protocol.saml20.extract;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import jakarta.servlet.http.HttpServletRequest;
import org.opensaml.common.binding.SAMLMessageContext;
import org.opensaml.ws.message.decoder.MessageDecodingException;
import org.opensaml.ws.security.SecurityPolicyResolver;
import org.opensaml.xml.security.SecurityException;
import org.opensaml.xml.security.credential.CredentialResolver;

public interface ExtractBindingAdapter {

    @SuppressWarnings("rawtypes")
    public SAMLMessageContext extractSAMLMessageContext(HttpServletRequest request) throws MessageDecodingException, SecurityException;

    public String extractSAMLMessage(HttpServletRequest request);

    public void setSecurityPolicyResolver(SecurityPolicyResolver securityPolicyResolver);

    public void buildSecurityPolicyResolver(byte[] trustKeyStore, String keyStoreType);

    public AppsSAML20Details getSaml20Detail();

    public void setSaml20Detail(AppsSAML20Details saml20Detail);

    public KeyStoreLoader getKeyStoreLoader();

    public CredentialResolver getCredentialResolver();
}
