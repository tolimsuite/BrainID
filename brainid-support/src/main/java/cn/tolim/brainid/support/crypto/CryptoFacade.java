package cn.tolim.brainid.support.crypto;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public final class CryptoFacade {

  private static final SecureRandom RANDOM = new SecureRandom();
  private static final String AES = "AES";
  private static final String AES_GCM = "AES/GCM/NoPadding";
  private static final String RSA = "RSA";
  private static final String RSA_CIPHER = "RSA/ECB/PKCS1Padding";
  private static final int AES_KEY_BITS = 256;
  private static final int GCM_IV_BYTES = 12;
  private static final int GCM_TAG_BITS = 128;

  private CryptoFacade() {}

  public static String sha256Hex(String value) {
    return hex(sha256(value.getBytes(StandardCharsets.UTF_8)));
  }

  public static String sha256Hex(byte[] value) {
    return hex(sha256(value));
  }

  public static byte[] sha256(byte[] value) {
    return digest("SHA-256", value);
  }

  public static byte[] md5(byte[] value) {
    return digest("MD5", value);
  }

  public static String md5Hex(byte[] value) {
    return hex(md5(value));
  }

  private static byte[] digest(String algorithm, byte[] value) {
    try {
      return MessageDigest.getInstance(algorithm).digest(value);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(algorithm + " is not available", e);
    }
  }

  public static String hex(byte[] value) {
    StringBuilder builder = new StringBuilder(value.length * 2);
    for (byte b : value) {
      builder.append(Character.forDigit((b >> 4) & 0xF, 16));
      builder.append(Character.forDigit(b & 0xF, 16));
    }
    return builder.toString();
  }

  public static int randomInt() {
    return RANDOM.nextInt();
  }

  public static byte[] randomBytes(int length) {
    byte[] bytes = new byte[length];
    RANDOM.nextBytes(bytes);
    return bytes;
  }

  public static String generateAesKey() throws GeneralSecurityException {
    KeyGenerator generator = KeyGenerator.getInstance(AES);
    generator.init(AES_KEY_BITS, RANDOM);
    return Base64.getEncoder().encodeToString(generator.generateKey().getEncoded());
  }

  public static String aesGcmEncrypt(String plaintext, String base64Key)
      throws GeneralSecurityException {
    byte[] iv = randomBytes(GCM_IV_BYTES);
    Cipher cipher = Cipher.getInstance(AES_GCM);
    cipher.init(Cipher.ENCRYPT_MODE, aesKey(base64Key), new GCMParameterSpec(GCM_TAG_BITS, iv));
    byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
    byte[] payload = new byte[iv.length + ciphertext.length];
    System.arraycopy(iv, 0, payload, 0, iv.length);
    System.arraycopy(ciphertext, 0, payload, iv.length, ciphertext.length);
    return Base64.getEncoder().encodeToString(payload);
  }

  public static String aesGcmDecrypt(String payload, String base64Key)
      throws GeneralSecurityException {
    byte[] decoded = Base64.getDecoder().decode(payload);
    if (decoded.length <= GCM_IV_BYTES) {
      throw new GeneralSecurityException("ciphertext is too short");
    }
    byte[] iv = Arrays.copyOfRange(decoded, 0, GCM_IV_BYTES);
    byte[] ciphertext = Arrays.copyOfRange(decoded, GCM_IV_BYTES, decoded.length);
    Cipher cipher = Cipher.getInstance(AES_GCM);
    cipher.init(Cipher.DECRYPT_MODE, aesKey(base64Key), new GCMParameterSpec(GCM_TAG_BITS, iv));
    return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
  }

  private static SecretKeySpec aesKey(String base64Key) {
    return new SecretKeySpec(Base64.getDecoder().decode(base64Key), AES);
  }

  public static KeyPair generateRsaKeyPair(int keySize) throws GeneralSecurityException {
    KeyPairGenerator generator = KeyPairGenerator.getInstance(RSA);
    generator.initialize(keySize, RANDOM);
    return generator.generateKeyPair();
  }

  public static RSAPublicKey loadRsaPublicKey(String base64Key) throws GeneralSecurityException {
    KeyFactory factory = KeyFactory.getInstance(RSA);
    return (RSAPublicKey)
        factory.generatePublic(new X509EncodedKeySpec(Base64.getMimeDecoder().decode(base64Key)));
  }

  public static RSAPrivateKey loadRsaPrivateKey(String base64Key) throws GeneralSecurityException {
    KeyFactory factory = KeyFactory.getInstance(RSA);
    return (RSAPrivateKey)
        factory.generatePrivate(new PKCS8EncodedKeySpec(Base64.getMimeDecoder().decode(base64Key)));
  }

  public static String rsaEncrypt(Key key, byte[] data) throws GeneralSecurityException {
    Cipher cipher = Cipher.getInstance(RSA_CIPHER);
    cipher.init(Cipher.ENCRYPT_MODE, key);
    return Base64.getEncoder().encodeToString(cipher.doFinal(data));
  }

  public static byte[] rsaDecrypt(Key key, byte[] data) throws GeneralSecurityException {
    Cipher cipher = Cipher.getInstance(RSA_CIPHER);
    cipher.init(Cipher.DECRYPT_MODE, key);
    return cipher.doFinal(data);
  }

  public static String base64(byte[] data) {
    return Base64.getEncoder().encodeToString(data);
  }

  public static byte[] decodeBase64(String data) {
    return Base64.getMimeDecoder().decode(data);
  }

  public static String pemEncode(String type, byte[] data) {
    String encoded = Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(data);
    return "-----BEGIN " + type + "-----\n" + encoded + "\n-----END " + type + "-----";
  }

  public static X509Certificate parseX509(byte[] der) throws CertificateException {
    return (X509Certificate)
        CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(der));
  }

  public static X509Certificate parseX509(InputStream inputStream) throws CertificateException {
    return (X509Certificate)
        CertificateFactory.getInstance("X.509").generateCertificate(inputStream);
  }

  public static X509Certificate parseX509Pem(String pem) throws CertificateException {
    String body = pem.replaceAll("-----BEGIN [^-]+-----", "").replaceAll("-----END [^-]+-----", "");
    return parseX509(Base64.getMimeDecoder().decode(body));
  }
}
