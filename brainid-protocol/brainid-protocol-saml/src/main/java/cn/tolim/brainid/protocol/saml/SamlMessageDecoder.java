package cn.tolim.brainid.protocol.saml;

import cn.tolim.brainid.protocol.saml.exception.SamlAuthenticationException;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.servlet.http.HttpServletRequest;
import net.shibboleth.shared.component.ComponentInitializationException;
import org.opensaml.core.xml.XMLObject;
import org.opensaml.core.xml.config.XMLObjectProviderRegistrySupport;
import org.opensaml.messaging.context.MessageContext;
import org.opensaml.messaging.decoder.MessageDecodingException;
import org.opensaml.saml.common.binding.BindingDescriptor;
import org.opensaml.saml.common.binding.SAMLBindingSupport;
import org.opensaml.saml.common.binding.decoding.SAMLMessageDecoder;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.binding.decoding.impl.HTTPPostDecoder;
import org.opensaml.saml.saml2.binding.decoding.impl.HTTPRedirectDeflateDecoder;

public final class SamlMessageDecoder {

  private final BindingDescriptor redirectBinding =
      binding(SAMLConstants.SAML2_REDIRECT_BINDING_URI, "Redirect", true);
  private final BindingDescriptor postBinding =
      binding(SAMLConstants.SAML2_POST_BINDING_URI, "POST", false);

  public DecodedSamlMessage decode(HttpServletRequest request) {
    OpenSamlRuntime.ensureInitialized();
    MessageContext messageContext;
    try {
      SAMLMessageDecoder decoder = decoder(request);
      decoder.decode();
      messageContext = decoder.getMessageContext();
    } catch (MessageDecodingException e) {
      throw new SamlAuthenticationException(
          "REQUEST_DECODE_FAILED", Messages.get("error.protocol.saml.request_decode_failed"), e);
    }
    Object rawMessage = messageContext.getMessage();
    if (!(rawMessage instanceof XMLObject message)) {
      throw new SamlAuthenticationException(
          "INVALID_REQUEST", Messages.get("error.protocol.saml.invalid_request"));
    }
    return new DecodedSamlMessage(message, SAMLBindingSupport.getRelayState(messageContext));
  }

  private SAMLMessageDecoder decoder(HttpServletRequest request) {
    try {
      if ("GET".equals(request.getMethod())) {
        HTTPRedirectDeflateDecoder decoder = new HTTPRedirectDeflateDecoder();
        decoder.setBindingDescriptor(redirectBinding);
        decoder.setHttpServletRequestSupplier(() -> request);
        decoder.setParserPool(XMLObjectProviderRegistrySupport.getParserPool());
        decoder.initialize();
        return decoder;
      }
      if ("POST".equals(request.getMethod())) {
        HTTPPostDecoder decoder = new HTTPPostDecoder();
        decoder.setBindingDescriptor(postBinding);
        decoder.setHttpServletRequestSupplier(() -> request);
        decoder.setParserPool(XMLObjectProviderRegistrySupport.getParserPool());
        decoder.initialize();
        return decoder;
      }
      throw new SamlAuthenticationException(
          "INVALID_REQUEST", Messages.get("error.protocol.saml.unsupported_method"));
    } catch (ComponentInitializationException e) {
      throw new SamlAuthenticationException(
          "REQUEST_DECODE_FAILED", Messages.get("error.protocol.saml.request_decode_failed"), e);
    }
  }

  private BindingDescriptor binding(String id, String shortName, boolean signatureCapable) {
    BindingDescriptor descriptor = new BindingDescriptor();
    descriptor.setId(id);
    descriptor.setShortName(shortName);
    descriptor.setSignatureCapable(signatureCapable);
    try {
      descriptor.initialize();
    } catch (ComponentInitializationException e) {
      throw new IllegalStateException(
          Messages.get("error.protocol.saml.initialization_failed"), e);
    }
    return descriptor;
  }
}
