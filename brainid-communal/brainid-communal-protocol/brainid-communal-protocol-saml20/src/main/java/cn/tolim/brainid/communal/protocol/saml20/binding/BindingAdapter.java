package cn.tolim.brainid.communal.protocol.saml20.binding;

import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.protocol.saml20.extract.ExtractBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.saml.AuthnRequestInfo;
import cn.tolim.brainid.communal.protocol.saml20.saml.SecurityPolicyDelegate;
import org.opensaml.messaging.encoder.MessageEncodingException;
import org.opensaml.saml.common.SignableSAMLObject;
import org.opensaml.saml.saml2.metadata.Endpoint;
import org.opensaml.security.credential.Credential;
import org.springframework.web.servlet.ModelAndView;

public interface BindingAdapter {

    public ModelAndView sendSAMLMessage(SignableSAMLObject samlMessage, Endpoint endpoint) throws MessageEncodingException;

    public void setSecurityPolicyResolver(SecurityPolicyDelegate securityPolicyResolver);

    public void setExtractBindingAdapter(ExtractBindingAdapter extractBindingAdapter);

    public void setRelayState(String relayState);

    public AppsSAML20Details getSaml20Details();

    public AuthnRequestInfo getAuthnRequestInfo();

    public void setAuthnRequestInfo(AuthnRequestInfo authnRequestInfo);

    public Credential getSigningCredential();

    public Credential getSpSigningCredential();

}