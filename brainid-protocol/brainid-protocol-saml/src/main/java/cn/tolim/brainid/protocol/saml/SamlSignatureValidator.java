package cn.tolim.brainid.protocol.saml;

import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.protocol.saml.exception.SamlAuthenticationException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.CertUtils;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.apache.commons.codec.binary.Base64;
import org.opensaml.saml.common.SignableSAMLObject;
import org.opensaml.saml.security.impl.SAMLSignatureProfileValidator;
import org.opensaml.security.SecurityException;
import org.opensaml.security.x509.BasicX509Credential;
import org.opensaml.xmlsec.signature.Signature;
import org.opensaml.xmlsec.signature.support.SignatureConstants;
import org.opensaml.xmlsec.signature.support.SignatureException;
import org.opensaml.xmlsec.signature.support.SignatureValidator;
import org.opensaml.xmlsec.crypto.XMLSigningUtil;
import org.springframework.util.StringUtils;

public final class SamlSignatureValidator {

  private static final Set<String> ALLOWED_SIGNATURE_ALGORITHMS =
      Set.of(
          SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256,
          SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA384,
          SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA512,
          SignatureConstants.ALGO_ID_SIGNATURE_ECDSA_SHA256,
          SignatureConstants.ALGO_ID_SIGNATURE_ECDSA_SHA384,
          SignatureConstants.ALGO_ID_SIGNATURE_ECDSA_SHA512);

  public void validate(
      HttpServletRequest request,
      SignableSAMLObject message,
      SamlProtocolConfig config,
      boolean requireSignature) {
    boolean getBinding = "GET".equals(request.getMethod());
    boolean signaturePresent = hasSignature(request, message, getBinding);
    if (!signaturePresent) {
      if (requireSignature || Boolean.TRUE.equals(config.getRequireSignedRequests())) {
        throw new SamlAuthenticationException(
            "SIGNATURE_REQUIRED", Messages.get("error.protocol.saml.signature_required"));
      }
      return;
    }
    if (!StringUtils.hasText(config.getSpSigningCertificate())) {
      throw new SamlAuthenticationException(
          "SIGNING_CERTIFICATE_MISSING",
          Messages.get("error.protocol.saml.signing_certificate_missing"));
    }
    BasicX509Credential credential = spCredential(config);
    if (getBinding) {
      validateRedirectSignature(request, credential);
    } else {
      validateXmlSignature(message, credential);
    }
  }

  private boolean hasSignature(
      HttpServletRequest request, SignableSAMLObject message, boolean getBinding) {
    if (getBinding) {
      return StringUtils.hasText(request.getParameter("Signature"))
          || StringUtils.hasText(request.getParameter("SigAlg"));
    }
    return message.getSignature() != null;
  }

  private BasicX509Credential spCredential(SamlProtocolConfig config) {
    try {
      X509Certificate certificate =
          CertUtils.loadCertFromString(config.getSpSigningCertificate());
      return new BasicX509Credential(certificate);
    } catch (RuntimeException e) {
      throw new SamlAuthenticationException(
          "SIGNING_CERTIFICATE_INVALID",
          Messages.get("error.protocol.saml.signing_certificate_invalid"),
          e);
    }
  }

  private void validateRedirectSignature(
      HttpServletRequest request, BasicX509Credential credential) {
    String signatureParam = request.getParameter("Signature");
    String sigAlg = request.getParameter("SigAlg");
    if (!StringUtils.hasText(signatureParam) || !StringUtils.hasText(sigAlg)) {
      throw new SamlAuthenticationException(
          "SIGNATURE_INVALID", Messages.get("error.protocol.saml.signature_invalid"));
    }
    if (!ALLOWED_SIGNATURE_ALGORITHMS.contains(sigAlg)) {
      throw new SamlAuthenticationException(
          "SIGNATURE_ALGORITHM_INVALID",
          Messages.get("error.protocol.saml.signature_algorithm_invalid"));
    }
    String signedContent = signedQueryContent(request);
    byte[] signatureBytes = Base64.decodeBase64(signatureParam);
    try {
      if (!XMLSigningUtil.verifyWithURI(
          credential,
          sigAlg,
          signatureBytes,
          signedContent.getBytes(StandardCharsets.UTF_8))) {
        throw new SamlAuthenticationException(
            "SIGNATURE_INVALID", Messages.get("error.protocol.saml.signature_invalid"));
      }
    } catch (SecurityException e) {
      throw new SamlAuthenticationException(
          "SIGNATURE_INVALID", Messages.get("error.protocol.saml.signature_invalid"), e);
    }
  }

  private String signedQueryContent(HttpServletRequest request) {
    String query = request.getQueryString();
    if (!StringUtils.hasText(query)) {
      throw new SamlAuthenticationException(
          "SIGNATURE_INVALID", Messages.get("error.protocol.saml.signature_invalid"));
    }
    List<String> retained = new ArrayList<>();
    boolean removed = false;
    for (String part : query.split("&")) {
      if (part.startsWith("Signature=")) {
        removed = true;
        continue;
      }
      retained.add(part);
    }
    if (!removed) {
      throw new SamlAuthenticationException(
          "SIGNATURE_INVALID", Messages.get("error.protocol.saml.signature_invalid"));
    }
    return String.join("&", retained);
  }

  private void validateXmlSignature(SignableSAMLObject message, BasicX509Credential credential) {
    Signature signature = message.getSignature();
    if (signature == null) {
      throw new SamlAuthenticationException(
          "SIGNATURE_INVALID", Messages.get("error.protocol.saml.signature_invalid"));
    }
    if (!ALLOWED_SIGNATURE_ALGORITHMS.contains(signature.getSignatureAlgorithm())) {
      throw new SamlAuthenticationException(
          "SIGNATURE_ALGORITHM_INVALID",
          Messages.get("error.protocol.saml.signature_algorithm_invalid"));
    }
    try {
      new SAMLSignatureProfileValidator().validate(signature);
      SignatureValidator.validate(signature, credential);
    } catch (SignatureException e) {
      throw new SamlAuthenticationException(
          "SIGNATURE_INVALID", Messages.get("error.protocol.saml.signature_invalid"), e);
    }
  }
}
