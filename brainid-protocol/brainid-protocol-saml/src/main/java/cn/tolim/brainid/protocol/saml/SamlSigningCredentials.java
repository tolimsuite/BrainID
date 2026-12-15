package cn.tolim.brainid.protocol.saml;

import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.protocol.saml.exception.SamlAuthenticationException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.CertUtils;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import org.opensaml.security.x509.BasicX509Credential;
import org.springframework.util.StringUtils;

public final class SamlSigningCredentials {

  private SamlSigningCredentials() {}

  public static BasicX509Credential create(SamlProtocolConfig config) {
    if (!StringUtils.hasText(config.getSigningCertificate())
        || !StringUtils.hasText(config.getSigningPrivateKey())) {
      throw new SamlAuthenticationException(
          "INVALID_CONFIG", Messages.get("error.protocol.saml.invalid_config"));
    }
    try {
      X509Certificate certificate =
          CertUtils.loadCertFromString(config.getSigningCertificate());
      PrivateKey privateKey = CertUtils.readPrivateKey(config.getSigningPrivateKey(), "");
      return new BasicX509Credential(certificate, privateKey);
    } catch (RuntimeException e) {
      throw new SamlAuthenticationException(
          "INVALID_CONFIG", Messages.get("error.protocol.saml.invalid_config"), e);
    }
  }
}
