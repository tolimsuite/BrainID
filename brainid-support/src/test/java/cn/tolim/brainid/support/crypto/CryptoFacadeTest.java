package cn.tolim.brainid.support.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.util.Base64;
import javax.crypto.BadPaddingException;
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
  void encryptsAndDecryptsRsa() throws Exception {
    KeyPair keyPair = CryptoFacade.generateRsaKeyPair(2048);
    String encrypted =
        CryptoFacade.rsaEncrypt(keyPair.getPublic(), "hello".getBytes(StandardCharsets.UTF_8));
    byte[] decrypted =
        CryptoFacade.rsaDecrypt(keyPair.getPrivate(), Base64.getDecoder().decode(encrypted));

    assertThat(new String(decrypted, StandardCharsets.UTF_8)).isEqualTo("hello");
  }
}
