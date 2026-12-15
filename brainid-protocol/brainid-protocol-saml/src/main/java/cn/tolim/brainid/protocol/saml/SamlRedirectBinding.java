package cn.tolim.brainid.protocol.saml;

import cn.tolim.brainid.protocol.saml.exception.SamlAuthenticationException;
import cn.tolim.brainid.support.i18n.Messages;
import java.io.ByteArrayOutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import org.opensaml.security.SecurityException;
import org.opensaml.security.x509.BasicX509Credential;
import org.opensaml.xmlsec.crypto.XMLSigningUtil;
import org.opensaml.xmlsec.signature.support.SignatureConstants;

public final class SamlRedirectBinding {

  private static final String SIGNATURE_ALGORITHM =
      SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256;

  private SamlRedirectBinding() {}

  public static String encodeSignedRedirect(
      String endpoint,
      String parameterName,
      String xml,
      String relayState,
      BasicX509Credential credential) {
    try {
      String encodedMessage = deflateAndBase64(xml);
      StringBuilder signedQuery = new StringBuilder();
      signedQuery
          .append(parameterName)
          .append('=')
          .append(URLEncoder.encode(encodedMessage, StandardCharsets.UTF_8));
      if (relayState != null) {
        signedQuery
            .append("&RelayState=")
            .append(URLEncoder.encode(relayState, StandardCharsets.UTF_8));
      }
      signedQuery
          .append("&SigAlg=")
          .append(URLEncoder.encode(SIGNATURE_ALGORITHM, StandardCharsets.UTF_8));
      byte[] signature =
          XMLSigningUtil.signWithURI(
              credential,
              SIGNATURE_ALGORITHM,
              signedQuery.toString().getBytes(StandardCharsets.UTF_8));
      String encodedSignature =
          URLEncoder.encode(
              Base64.getEncoder().encodeToString(signature), StandardCharsets.UTF_8);
      String separator = endpoint.contains("?") ? "&" : "?";
      return endpoint + separator + signedQuery + "&Signature=" + encodedSignature;
    } catch (SecurityException | java.io.IOException e) {
      throw new SamlAuthenticationException(
          "REDIRECT_SIGN_FAILED",
          Messages.get("error.protocol.saml.redirect_sign_failed"),
          e);
    }
  }

  private static String deflateAndBase64(String xml) throws java.io.IOException {
    ByteArrayOutputStream compressed = new ByteArrayOutputStream();
    try (DeflaterOutputStream deflater =
        new DeflaterOutputStream(
            compressed, new Deflater(Deflater.DEFAULT_COMPRESSION, true))) {
      deflater.write(xml.getBytes(StandardCharsets.UTF_8));
    }
    return Base64.getEncoder().encodeToString(compressed.toByteArray());
  }
}
