package cn.tolim.brainid.support.util;

import cn.tolim.brainid.support.crypto.CryptoFacade;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import java.io.InputStream;
import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateEncodingException;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Date;
import javax.security.auth.x500.X500Principal;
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

  public static X500Principal buildX500Principal(
      String commonName,
      String organization,
      String locality,
      String state,
      String country,
      String organizationalUnit) {
    return new X500Principal(
        "CN="
            + escape(commonName)
            + ",OU="
            + escape(organizationalUnit)
            + ",O="
            + escape(organization)
            + ",L="
            + escape(locality)
            + ",ST="
            + escape(state)
            + ",C="
            + escape(country));
  }

  public static String getCertificate(
      X500Principal subject,
      X500Principal issuer,
      BigInteger serial,
      Date notBefore,
      Date notAfter,
      PublicKey publicKey,
      PrivateKey privateKey) {
    try {
      return toPem(
          "CERTIFICATE",
          CryptoFacade.generateSelfSignedCertificate(
              subject, issuer, serial, notBefore, notAfter, publicKey, privateKey));
    } catch (Exception e) {
      throw new BrainIdException(Messages.get("error.support.cert.generate_failed"), e);
    }
  }

  public static PrivateKey readPrivateKey(String privateKey, String password) {
    try {
      return CryptoFacade.loadRsaPrivateKey(stripPem(privateKey));
    } catch (GeneralSecurityException e) {
      throw new BrainIdException(Messages.get("error.support.cert.read_private_key_failed"), e);
    }
  }

  public static PublicKey readPublicKey(String publicKey, String password) {
    try {
      return CryptoFacade.loadRsaPublicKey(stripPem(publicKey));
    } catch (GeneralSecurityException e) {
      throw new BrainIdException(Messages.get("error.support.cert.read_public_key_failed"), e);
    }
  }

  private static String stripPem(String value) {
    return value.replaceAll("-----BEGIN [^-]+-----", "").replaceAll("-----END [^-]+-----", "");
  }

  private static String escape(String value) {
    if (value == null) {
      return "";
    }
    return value
        .replace("\\", "\\\\")
        .replace(",", "\\,")
        .replace("+", "\\+")
        .replace("\"", "\\\"")
        .replace("<", "\\<")
        .replace(">", "\\>")
        .replace(";", "\\;")
        .replace("=", "\\=");
  }

  public static String encodePem(Certificate certificate) {
    try {
      return toPem("CERTIFICATE", certificate.getEncoded());
    } catch (CertificateEncodingException e) {
      throw new BrainIdException(Messages.get("error.support.cert.encode_failed"), e);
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
      logger.error(Messages.get("log.support.cert.load_failed"), e);
      throw new BrainIdException(e.getMessage(), e);
    }
  }

  public static X509Certificate loadCertFromInputStream(InputStream inputStream) throws Exception {
    try {
      return CryptoFacade.parseX509(inputStream);
    } catch (CertificateException e) {
      logger.error(Messages.get("log.support.cert.not_x509"), e);
      throw new BrainIdException(Messages.get("error.support.cert.unrecognized"), e);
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
