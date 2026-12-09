package cn.tolim.brainid.support.util;

import cn.tolim.brainid.support.crypto.CryptoFacade;
import cn.tolim.brainid.support.exception.BrainIdException;
import java.io.InputStream;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateEncodingException;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import okhttp3.CertificatePinner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CertUtils {
  public static final String BEGIN_CERT = "-----BEGIN CERTIFICATE-----\n";
  public static final String END_CERT = "-----END CERTIFICATE-----";
  public static final String BEGIN_KEY = "-----BEGIN RSA PRIVATE KEY-----\n";
  public static final String END_KEY = "-----END RSA PRIVATE KEY-----";
  private static final Logger logger = LoggerFactory.getLogger(CertUtils.class);

  public static String getCertificate(Certificate certificate) {
    return encodePem(certificate);
  }

  public static String encodePem(Certificate certificate) {
    try {
      return toPem("CERTIFICATE", certificate.getEncoded());
    } catch (CertificateEncodingException e) {
      throw new BrainIdException("Failed to encode certificate", e);
    }
  }

  public static String encodePem(PrivateKey privateKey) {
    return toPem("PRIVATE KEY", privateKey.getEncoded());
  }

  public static String encodePem(PublicKey publicKey) {
    return toPem("PUBLIC KEY", publicKey.getEncoded());
  }

  protected static String toPem(String type, byte[] data) {
    return CryptoFacade.pemEncode(type, data);
  }

  public static String keyCleanup(String pem) {
    return pem.replace(BEGIN_CERT, "")
        .replace(END_CERT, "")
        .replace(BEGIN_KEY, "")
        .replace(END_KEY, "")
        .replace("\n", "")
        .trim();
  }

  public static X509Certificate loadCertFromString(String pem) {
    try {
      return CryptoFacade.parseX509Pem(pem);
    } catch (CertificateException | IllegalArgumentException e) {
      logger.error("failed to load certificate", e);
      throw new BrainIdException(e.getMessage(), e);
    }
  }

  public static X509Certificate loadCertFromInputStream(InputStream inputStream) throws Exception {
    try {
      return CryptoFacade.parseX509(inputStream);
    } catch (CertificateException e) {
      logger.error("certificate is not a valid X.509 certificate", e);
      throw new BrainIdException("Unrecognized certificate; expected X.509", e);
    }
  }

  public static String getSubjectDN(X509Certificate certificate) {
    String s = certificate.getSubjectX500Principal().toString();
    s = s.substring("CN=".length(), s.indexOf(','));
    return s;
  }

  public static String getIssuerDN(X509Certificate certificate) {
    String s = certificate.getIssuerX500Principal().toString();
    s = s.substring("CN=".length(), s.indexOf(','));
    return s;
  }

  public static String getNotAfter(X509Certificate certificate) {
    return certificate.getNotAfter().toString();
  }

  public static String getPin(X509Certificate certificate) {
    String pin = CertificatePinner.pin(certificate);
    pin = pin.substring("sha256/".length());
    return pin;
  }

  public static String isRoot(X509Certificate certificate) {
    return String.valueOf(
        certificate.getSubjectX500Principal().equals(certificate.getIssuerX500Principal()));
  }
}
