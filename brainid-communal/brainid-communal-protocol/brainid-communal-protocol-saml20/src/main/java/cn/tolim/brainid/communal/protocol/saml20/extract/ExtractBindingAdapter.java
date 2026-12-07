package cn.tolim.brainid.communal.protocol.saml20.extract;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.protocol.saml20.saml.SecurityPolicyDelegate;
import jakarta.servlet.http.HttpServletRequest;
import org.opensaml.messaging.context.MessageContext;
import org.opensaml.messaging.decoder.MessageDecodingException;
import org.opensaml.security.SecurityException;
import org.opensaml.security.credential.CredentialResolver;

public interface ExtractBindingAdapter {

    public MessageContext extractSAMLMessageContext(HttpServletRequest request) throws MessageDecodingException, SecurityException;

    public String extractSAMLMessage(HttpServletRequest request);

    public void setSecurityPolicyResolver(SecurityPolicyDelegate securityPolicyResolver);

    public void buildSecurityPolicyResolver(byte[] trustKeyStore, String keyStoreType);

    public AppsSAML20Details getSaml20Detail();

    public void setSaml20Detail(AppsSAML20Details saml20Detail);

    public KeyStoreLoader getKeyStoreLoader();

    public CredentialResolver getCredentialResolver();
}