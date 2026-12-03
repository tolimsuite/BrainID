package cn.tolim.brainid.communal.protocol.saml20.binding;

import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.protocol.saml20.extract.ExtractBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.saml.AuthnRequestInfo;
import org.opensaml.common.SignableSAMLObject;
import org.opensaml.saml2.metadata.Endpoint;
import org.opensaml.ws.message.encoder.MessageEncodingException;
import org.opensaml.ws.security.SecurityPolicyResolver;
import org.opensaml.xml.security.credential.Credential;
import org.springframework.web.servlet.ModelAndView;

public interface BindingAdapter {

    public ModelAndView sendSAMLMessage(SignableSAMLObject samlMessage, Endpoint endpoint) throws MessageEncodingException;

    public void setSecurityPolicyResolver(SecurityPolicyResolver securityPolicyResolver);

    public void setExtractBindingAdapter(ExtractBindingAdapter extractBindingAdapter);

    public void setRelayState(String relayState);

    public AppsSAML20Details getSaml20Details();

    public AuthnRequestInfo getAuthnRequestInfo();

    public void setAuthnRequestInfo(AuthnRequestInfo authnRequestInfo);

    public Credential getSigningCredential();

    public Credential getSpSigningCredential();

}
