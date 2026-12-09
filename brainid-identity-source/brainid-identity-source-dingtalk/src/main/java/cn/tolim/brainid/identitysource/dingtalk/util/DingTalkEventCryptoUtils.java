package cn.tolim.brainid.identitysource.dingtalk.util;

import cn.tolim.brainid.support.crypto.CryptoFacade;
import java.io.ByteArrayOutputStream;
import java.io.Serial;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

public class DingTalkEventCryptoUtils {

  private static final SecureRandom RANDOM = new SecureRandom();
  private static final int AES_ENCODE_KEY_LENGTH = 43;
  private static final int RANDOM_LENGTH = 16;
  private static final java.nio.charset.Charset UTF_8 = StandardCharsets.UTF_8;

  private final byte[] aesKey;
  private final String token;
  private final String corpId;

  public DingTalkEventCryptoUtils(String token, String encodingAesKey, String corpId)
      throws DingTalkEncryptException {
    if (encodingAesKey == null || encodingAesKey.length() != AES_ENCODE_KEY_LENGTH) {
      throw new DingTalkEncryptException(DingTalkEncryptException.AES_KEY_ILLEGAL);
    }
    this.token = token;
    this.corpId = corpId;
    this.aesKey = Base64.getDecoder().decode(encodingAesKey + "=");
  }

  public Map<String, String> getEncryptedMap(String plaintext) throws DingTalkEncryptException {
    return getEncryptedMap(plaintext, System.currentTimeMillis(), Utils.getRandomStr(16));
  }

  public Map<String, String> getEncryptedMap(String plaintext, Long timeStamp, String nonce)
      throws DingTalkEncryptException {
    if (plaintext == null) {
      throw new DingTalkEncryptException(DingTalkEncryptException.ENCRYPTION_PLAINTEXT_ILLEGAL);
    }
    if (timeStamp == null) {
      throw new DingTalkEncryptException(DingTalkEncryptException.ENCRYPTION_TIMESTAMP_ILLEGAL);
    }
    if (nonce == null) {
      throw new DingTalkEncryptException(DingTalkEncryptException.ENCRYPTION_NONCE_ILLEGAL);
    }
    String encrypt = encrypt(Utils.getRandomStr(RANDOM_LENGTH), plaintext);
    String signature = getSignature(token, String.valueOf(timeStamp), nonce, encrypt);
    Map<String, String> result = new HashMap<>(4);
    result.put("msg_signature", signature);
    result.put("encrypt", encrypt);
    result.put("timeStamp", String.valueOf(timeStamp));
    result.put("nonce", nonce);
    return result;
  }

  public String getDecryptMsg(
      String msgSignature, String timeStamp, String nonce, String encryptMsg)
      throws DingTalkEncryptException {
    String signature = getSignature(token, timeStamp, nonce, encryptMsg);
    if (!signature.equals(msgSignature)) {
      throw new DingTalkEncryptException(DingTalkEncryptException.COMPUTE_SIGNATURE_ERROR);
    }
    return decrypt(encryptMsg);
  }

  private String encrypt(String random, String plaintext) throws DingTalkEncryptException {
    try {
      byte[] randomBytes = random.getBytes(UTF_8);
      byte[] plaintextBytes = plaintext.getBytes(UTF_8);
      byte[] lengthBytes = Utils.int2Bytes(plaintextBytes.length);
      byte[] corpIdBytes = corpId.getBytes(UTF_8);
      ByteArrayOutputStream stream = new ByteArrayOutputStream();
      stream.writeBytes(randomBytes);
      stream.writeBytes(lengthBytes);
      stream.writeBytes(plaintextBytes);
      stream.writeBytes(corpIdBytes);
      stream.writeBytes(PKCS7Padding.getPaddingBytes(stream.size()));
      byte[] encrypted =
          CryptoFacade.aesCbcEncrypt(
              aesKey, Arrays.copyOfRange(aesKey, 0, 16), stream.toByteArray());
      return Base64.getEncoder().encodeToString(encrypted);
    } catch (GeneralSecurityException e) {
      throw new DingTalkEncryptException(DingTalkEncryptException.COMPUTE_ENCRYPT_TEXT_ERROR);
    }
  }

  private String decrypt(String text) throws DingTalkEncryptException {
    byte[] decrypted;
    try {
      byte[] encrypted = Base64.getDecoder().decode(text);
      decrypted = CryptoFacade.aesCbcDecrypt(aesKey, Arrays.copyOfRange(aesKey, 0, 16), encrypted);
    } catch (GeneralSecurityException e) {
      throw new DingTalkEncryptException(DingTalkEncryptException.COMPUTE_DECRYPT_TEXT_ERROR);
    }

    try {
      byte[] bytes = PKCS7Padding.removePaddingBytes(decrypted);
      byte[] networkOrder = Arrays.copyOfRange(bytes, 16, 20);
      int plaintextLength = Utils.bytes2int(networkOrder);
      String plaintext = new String(Arrays.copyOfRange(bytes, 20, 20 + plaintextLength), UTF_8);
      String fromCorpId =
          new String(Arrays.copyOfRange(bytes, 20 + plaintextLength, bytes.length), UTF_8);
      if (!fromCorpId.equals(corpId)) {
        throw new DingTalkEncryptException(
            DingTalkEncryptException.COMPUTE_DECRYPT_TEXT_CORPID_ERROR);
      }
      return plaintext;
    } catch (DingTalkEncryptException e) {
      throw e;
    } catch (Exception e) {
      throw new DingTalkEncryptException(
          DingTalkEncryptException.COMPUTE_DECRYPT_TEXT_LENGTH_ERROR);
    }
  }

  public String getSignature(String token, String timestamp, String nonce, String encrypt) {
    String[] array = new String[] {token, timestamp, nonce, encrypt};
    Arrays.sort(array);
    StringBuilder builder = new StringBuilder();
    for (String value : array) {
      builder.append(value);
    }
    return CryptoFacade.sha1Hex(builder.toString().getBytes(UTF_8));
  }

  public static class Utils {

    private static final String RANDOM_CHARS =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

    private Utils() {}

    public static String getRandomStr(int count) {
      StringBuilder builder = new StringBuilder(count);
      for (int i = 0; i < count; i++) {
        builder.append(RANDOM_CHARS.charAt(RANDOM.nextInt(RANDOM_CHARS.length())));
      }
      return builder.toString();
    }

    public static byte[] int2Bytes(int count) {
      return new byte[] {
        (byte) (count >> 24 & 255),
        (byte) (count >> 16 & 255),
        (byte) (count >> 8 & 255),
        (byte) (count & 255)
      };
    }

    public static int bytes2int(byte[] bytes) {
      int count = 0;
      for (byte value : bytes) {
        count <<= 8;
        count |= value & 255;
      }
      return count;
    }
  }

  public static class PKCS7Padding {

    private static final int BLOCK_SIZE = 32;

    private PKCS7Padding() {}

    public static byte[] getPaddingBytes(int count) {
      int amountToPad = BLOCK_SIZE - count % BLOCK_SIZE;
      if (amountToPad == 0) {
        amountToPad = BLOCK_SIZE;
      }
      byte[] padding = new byte[amountToPad];
      Arrays.fill(padding, (byte) amountToPad);
      return padding;
    }

    public static byte[] removePaddingBytes(byte[] decrypted) {
      int pad = decrypted[decrypted.length - 1];
      if (pad < 1 || pad > BLOCK_SIZE) {
        pad = 0;
      }
      return Arrays.copyOfRange(decrypted, 0, decrypted.length - pad);
    }
  }

  public static class DingTalkEncryptException extends Exception {

    @Serial private static final long serialVersionUID = -2362952572447428173L;
    public static final int SUCCESS = 0;
    public static final int ENCRYPTION_PLAINTEXT_ILLEGAL = 900001;
    public static final int ENCRYPTION_TIMESTAMP_ILLEGAL = 900002;
    public static final int ENCRYPTION_NONCE_ILLEGAL = 900003;
    public static final int AES_KEY_ILLEGAL = 900004;
    public static final int SIGNATURE_NOT_MATCH = 900005;
    public static final int COMPUTE_SIGNATURE_ERROR = 900006;
    public static final int COMPUTE_ENCRYPT_TEXT_ERROR = 900007;
    public static final int COMPUTE_DECRYPT_TEXT_ERROR = 900008;
    public static final int COMPUTE_DECRYPT_TEXT_LENGTH_ERROR = 900009;
    public static final int COMPUTE_DECRYPT_TEXT_CORPID_ERROR = 900010;

    private static final Map<Integer, String> MESSAGES = new HashMap<>();

    static {
      MESSAGES.put(SUCCESS, "Success");
      MESSAGES.put(ENCRYPTION_PLAINTEXT_ILLEGAL, "Invalid plaintext for encryption");
      MESSAGES.put(ENCRYPTION_TIMESTAMP_ILLEGAL, "Invalid timestamp for encryption");
      MESSAGES.put(ENCRYPTION_NONCE_ILLEGAL, "Invalid nonce for encryption");
      MESSAGES.put(AES_KEY_ILLEGAL, "Invalid AES key");
      MESSAGES.put(SIGNATURE_NOT_MATCH, "Signature does not match");
      MESSAGES.put(COMPUTE_SIGNATURE_ERROR, "Failed to compute the signature");
      MESSAGES.put(COMPUTE_ENCRYPT_TEXT_ERROR, "Failed to encrypt the plaintext");
      MESSAGES.put(COMPUTE_DECRYPT_TEXT_ERROR, "Failed to decrypt the ciphertext");
      MESSAGES.put(COMPUTE_DECRYPT_TEXT_LENGTH_ERROR, "Decrypted content length mismatch");
      MESSAGES.put(COMPUTE_DECRYPT_TEXT_CORPID_ERROR, "Decrypted corpId mismatch");
    }

    private final Integer code;

    public DingTalkEncryptException(Integer exceptionCode) {
      super(MESSAGES.get(exceptionCode));
      this.code = exceptionCode;
    }

    public Integer getCode() {
      return code;
    }
  }
}
