package cn.tolim.brainid.protocol.saml;

import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.protocol.saml.exception.SamlAuthenticationException;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.servlet.http.HttpServletRequest;
import org.opensaml.saml.saml2.core.AuthnRequest;
import org.opensaml.saml.saml2.core.Issuer;

public final class SamlAuthnRequestDecoder {

  private final SamlMessageDecoder messageDecoder;
  private final SamlSignatureValidator signatureValidator;

  public SamlAuthnRequestDecoder() {
    this(new SamlMessageDecoder(), new SamlSignatureValidator());
  }

  SamlAuthnRequestDecoder(
      SamlMessageDecoder messageDecoder, SamlSignatureValidator signatureValidator) {
    this.messageDecoder = messageDecoder;
    this.signatureValidator = signatureValidator;
  }

  public SamlAuthnRequest decode(HttpServletRequest request, SamlProtocolConfig config) {
    DecodedSamlMessage decoded = this.messageDecoder.decode(request);
    if (!(decoded.message() instanceof AuthnRequest authnRequest)) {
      throw new SamlAuthenticationException(
          "INVALID_REQUEST", Messages.get("error.protocol.saml.invalid_request"));
    }
    String issuer =
        authnRequest.getIssuer() == null ? null : authnRequest.getIssuer().getValue();
    if (authnRequest.getVersion() == null || authnRequest.getVersion().getMajorVersion() != 2) {
      throw new SamlAuthenticationException(
          "INVALID_REQUEST", Messages.get("error.protocol.saml.invalid_request"));
    }
    this.signatureValidator.validate(request, authnRequest, config, false);
    return SamlAuthnRequest.builder()
        .id(authnRequest.getID())
        .issuer(issuer)
        .destination(authnRequest.getDestination())
        .assertionConsumerServiceUrl(authnRequest.getAssertionConsumerServiceURL())
        .relayState(decoded.relayState())
        .issueInstant(authnRequest.getIssueInstant())
        .build();
  }
}
