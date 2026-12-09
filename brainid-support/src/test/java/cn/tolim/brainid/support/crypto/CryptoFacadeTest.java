package cn.tolim.brainid.support.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.BadPaddingException;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

class CryptoFacadeTest {

  @Test
  void hashesWithSha256() {
    assertThat(CryptoFacade.sha256Hex("abc"))
        .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
  }

  @Test
  void encryptsAndDecryptsAesGcm() throws Exception {
    String key = CryptoFacade.generateAesKey();
    String payload = CryptoFacade.aesGcmEncrypt("hello", key);

    assertThat(payload).isNotEqualTo("hello");
    assertThat(CryptoFacade.aesGcmDecrypt(payload, key)).isEqualTo("hello");
  }

  @Test
  void rejectsWrongAesKey() throws Exception {
    String payload = CryptoFacade.aesGcmEncrypt("hello", CryptoFacade.generateAesKey());
    String otherKey = CryptoFacade.generateAesKey();

    assertThatThrownBy(() -> CryptoFacade.aesGcmDecrypt(payload, otherKey))
        .isInstanceOf(BadPaddingException.class);
  }

  @Test
  void decryptsAesCbcNoPadding() throws Exception {
    String secret = "feishu-secret";
    byte[] iv = CryptoFacade.randomBytes(16);
    byte[] key = CryptoFacade.sha256(secret.getBytes(StandardCharsets.UTF_8));
    byte[] plaintext = "hello".getBytes(StandardCharsets.UTF_8);
    int padding = 16 - plaintext.length % 16;
    byte[] padded = new byte[plaintext.length + padding];
    System.arraycopy(plaintext, 0, padded, 0, plaintext.length);
    Arrays.fill(padded, plaintext.length, padded.length, (byte) padding);
    Cipher cipher = Cipher.getInstance("AES/CBC/NoPadding");
    cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(iv));
    byte[] encrypted = cipher.doFinal(padded);
    byte[] payload = new byte[iv.length + encrypted.length];
    System.arraycopy(iv, 0, payload, 0, iv.length);
    System.arraycopy(encrypted, 0, payload, iv.length, encrypted.length);

    assertThat(CryptoFacade.aesCbcDecrypt(Base64.getEncoder().encodeToString(payload), secret))
        .isEqualTo("hello");
  }

  @Test
  void encryptsAndDecryptsRsa() throws Exception {
    KeyPair keyPair = CryptoFacade.generateRsaKeyPair(2048);
    String encrypted =
        CryptoFacade.rsaEncrypt(keyPair.getPublic(), "hello".getBytes(StandardCharsets.UTF_8));
    byte[] decrypted =
        CryptoFacade.rsaDecrypt(keyPair.getPrivate(), Base64.getDecoder().decode(encrypted));

    assertThat(new String(decrypted, StandardCharsets.UTF_8)).isEqualTo("hello");
  }
}
