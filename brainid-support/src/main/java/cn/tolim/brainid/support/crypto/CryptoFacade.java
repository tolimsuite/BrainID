package cn.tolim.brainid.support.crypto;

import cn.tolim.brainid.support.i18n.Messages;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.security.auth.x500.X500Principal;

public final class CryptoFacade {

  private static final SecureRandom RANDOM = new SecureRandom();
  private static final String AES = "AES";
  private static final String AES_GCM = "AES/GCM/NoPadding";
  private static final String AES_CBC_NO_PADDING = "AES/CBC/NoPadding";
  private static final String RSA = "RSA";
  private static final String RSA_CIPHER = "RSA/ECB/PKCS1Padding";
  private static final int AES_KEY_BITS = 256;
  private static final int GCM_IV_BYTES = 12;
  private static final int CBC_IV_BYTES = 16;
  private static final int GCM_TAG_BITS = 128;
  private static final String SHA256_WITH_RSA = "SHA256withRSA";
  private static final byte[] SHA256_WITH_RSA_OID = {
    0x2A, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xF7, 0x0D, 0x01, 0x01, 0x0B
  };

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
      throw new IllegalStateException(
          Messages.get("error.support.crypto.algorithm_unavailable", algorithm), e);
    }
  }

  public static byte[] hmacSha256(byte[] key, byte[] value) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(key, "HmacSHA256"));
      return mac.doFinal(value);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(
          Messages.get("error.support.crypto.algorithm_unavailable", "HmacSHA256"), e);
    }
  }

  public static boolean constantTimeEquals(byte[] left, byte[] right) {
    return MessageDigest.isEqual(left, right);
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
      throw new GeneralSecurityException(Messages.get("error.support.crypto.ciphertext_too_short"));
    }
    byte[] iv = Arrays.copyOfRange(decoded, 0, GCM_IV_BYTES);
    byte[] ciphertext = Arrays.copyOfRange(decoded, GCM_IV_BYTES, decoded.length);
    Cipher cipher = Cipher.getInstance(AES_GCM);
    cipher.init(Cipher.DECRYPT_MODE, aesKey(base64Key), new GCMParameterSpec(GCM_TAG_BITS, iv));
    return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
  }

  public static byte[] aesCbcEncrypt(byte[] key, byte[] iv, byte[] data)
      throws GeneralSecurityException {
    return aesCbc(Cipher.ENCRYPT_MODE, key, iv, data);
  }

  public static byte[] aesCbcDecrypt(byte[] key, byte[] iv, byte[] data)
      throws GeneralSecurityException {
    return aesCbc(Cipher.DECRYPT_MODE, key, iv, data);
  }

  private static byte[] aesCbc(int mode, byte[] key, byte[] iv, byte[] data)
      throws GeneralSecurityException {
    Cipher cipher = Cipher.getInstance(AES_CBC_NO_PADDING);
    cipher.init(mode, new SecretKeySpec(key, AES), new IvParameterSpec(iv));
    return cipher.doFinal(data);
  }

  public static byte[] sha1(byte[] value) {
    return digest("SHA-1", value);
  }

  public static String sha1Hex(byte[] value) {
    return hex(sha1(value));
  }

  public static String aesCbcDecrypt(String payload, String secret)
      throws GeneralSecurityException {
    byte[] decoded = Base64.getDecoder().decode(payload);
    if (decoded.length < CBC_IV_BYTES) {
      throw new GeneralSecurityException(Messages.get("error.support.crypto.ciphertext_too_short"));
    }
    byte[] iv = Arrays.copyOfRange(decoded, 0, CBC_IV_BYTES);
    byte[] ciphertext = Arrays.copyOfRange(decoded, CBC_IV_BYTES, decoded.length);
    Cipher cipher = Cipher.getInstance(AES_CBC_NO_PADDING);
    cipher.init(
        Cipher.DECRYPT_MODE,
        new SecretKeySpec(sha256(secret.getBytes(StandardCharsets.UTF_8)), AES),
        new IvParameterSpec(iv));
    byte[] plaintext = cipher.doFinal(ciphertext);
    int end = plaintext.length;
    while (end > 0 && (plaintext[end - 1] & 0xFF) <= 0x10) {
      end--;
    }
    return new String(plaintext, 0, end, StandardCharsets.UTF_8);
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

  public static byte[] generateSelfSignedCertificate(
      X500Principal subject,
      X500Principal issuer,
      BigInteger serial,
      Date notBefore,
      Date notAfter,
      PublicKey publicKey,
      PrivateKey privateKey)
      throws GeneralSecurityException {
    byte[] algorithm = algorithmIdentifier();
    byte[] tbsCertificate =
        sequence(
            concat(
                explicit(0, integer(BigInteger.valueOf(2))),
                integer(serial),
                algorithm,
                issuer.getEncoded(),
                sequence(time(notBefore), time(notAfter)),
                subject.getEncoded(),
                publicKey.getEncoded()));
    Signature signature = Signature.getInstance(SHA256_WITH_RSA);
    signature.initSign(privateKey);
    signature.update(tbsCertificate);
    return sequence(concat(tbsCertificate, algorithm, bitString(signature.sign())));
  }

  private static byte[] algorithmIdentifier() {
    return sequence(concat(oid(SHA256_WITH_RSA_OID), new byte[] {0x05, 0x00}));
  }

  private static byte[] time(Date value) {
    Instant instant = value.toInstant();
    int year = instant.atZone(ZoneOffset.UTC).getYear();
    if (year >= 1950 && year <= 2049) {
      String formatted =
          DateTimeFormatter.ofPattern("yyMMddHHmmss'Z'").withZone(ZoneOffset.UTC).format(instant);
      return tlv(0x17, formatted.getBytes(StandardCharsets.US_ASCII));
    }
    String formatted =
        DateTimeFormatter.ofPattern("yyyyMMddHHmmss'Z'").withZone(ZoneOffset.UTC).format(instant);
    return tlv(0x18, formatted.getBytes(StandardCharsets.US_ASCII));
  }

  private static byte[] integer(BigInteger value) {
    return tlv(0x02, value.toByteArray());
  }

  private static byte[] oid(byte[] value) {
    return tlv(0x06, value);
  }

  private static byte[] bitString(byte[] value) {
    byte[] content = new byte[value.length + 1];
    System.arraycopy(value, 0, content, 1, value.length);
    return tlv(0x03, content);
  }

  private static byte[] sequence(byte[]... parts) {
    return tlv(0x30, concat(parts));
  }

  private static byte[] explicit(int tag, byte[] value) {
    return tlv(0xA0 | tag, value);
  }

  private static byte[] tlv(int tag, byte[] value) {
    return concat(new byte[] {(byte) tag}, length(value.length), value);
  }

  private static byte[] length(int value) {
    if (value < 0x80) {
      return new byte[] {(byte) value};
    }
    int bytes = 0;
    for (int remaining = value; remaining > 0; remaining >>>= 8) {
      bytes++;
    }
    byte[] encoded = new byte[bytes + 1];
    encoded[0] = (byte) (0x80 | bytes);
    for (int i = 0; i < bytes; i++) {
      encoded[bytes - i] = (byte) (value >>> (8 * i));
    }
    return encoded;
  }

  private static byte[] concat(byte[]... parts) {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    for (byte[] part : parts) {
      out.writeBytes(part);
    }
    return out.toByteArray();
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
