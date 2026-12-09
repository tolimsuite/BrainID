package cn.tolim.brainid.support.util;

import cn.tolim.brainid.support.crypto.CryptoFacade;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import lombok.AllArgsConstructor;
import lombok.Data;

public class RsaUtils {

  public static final String PRIVATE_KEY = "PRIVATE_KEY";
  public static final String PUBLIC_KEY = "PUBLIC_KEY";
  private static final int MIN_KEY_SIZE = 2048;

  public static RsaResult getKeys(int keySize) {
    if (keySize < MIN_KEY_SIZE) {
      throw new IllegalArgumentException("RSA key size must be at least 2048 bits");
    }
    try {
      KeyPair keyPair = CryptoFacade.generateRsaKeyPair(keySize);
      return new RsaResult(keyPair.getPrivate(), keyPair.getPublic());
    } catch (Exception e) {
      throw new IllegalStateException("RSA key generation failed", e);
    }
  }

  public static RSAPublicKey loadPublicKey(String publicKeyStr) throws Exception {
    try {
      return CryptoFacade.loadRsaPublicKey(publicKeyStr);
    } catch (Exception e) {
      throw new Exception("Invalid public key", e);
    }
  }

  public static RSAPrivateKey loadPrivateKey(String privateKeyStr) throws Exception {
    try {
      return CryptoFacade.loadRsaPrivateKey(privateKeyStr);
    } catch (Exception e) {
      throw new Exception("Invalid private key", e);
    }
  }

  public static String encrypt(RSAPublicKey publicKey, byte[] plainTextData) throws Exception {
    if (publicKey == null) {
      throw new Exception("Encryption public key is required");
    }
    return CryptoFacade.rsaEncrypt(publicKey, plainTextData);
  }

  public static String encrypt(RSAPrivateKey privateKey, byte[] plainTextData) throws Exception {
    if (privateKey == null) {
      throw new Exception("Encryption private key is required");
    }
    return CryptoFacade.rsaEncrypt(privateKey, plainTextData);
  }

  public static String decrypt(RSAPrivateKey privateKey, byte[] cipherData) throws Exception {
    if (privateKey == null) {
      throw new Exception("Decryption private key is required");
    }
    return new String(CryptoFacade.rsaDecrypt(privateKey, cipherData));
  }

  public static String decrypt(RSAPublicKey publicKey, byte[] cipherData) throws Exception {
    if (publicKey == null) {
      throw new Exception("Decryption public key is required");
    }
    return new String(CryptoFacade.rsaDecrypt(publicKey, cipherData));
  }

  public static String base64ToStr(byte[] b) {
    return CryptoFacade.base64(b);
  }

  public static byte[] strToBase64(String str) {
    return CryptoFacade.decodeBase64(str);
  }

  @Data
  @AllArgsConstructor
  public static class RsaResult {
    private PrivateKey privateKey;
    private PublicKey publicKey;
  }
}
