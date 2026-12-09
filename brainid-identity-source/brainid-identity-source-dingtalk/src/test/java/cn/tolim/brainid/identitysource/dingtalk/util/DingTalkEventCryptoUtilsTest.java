package cn.tolim.brainid.identitysource.dingtalk.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DingTalkEventCryptoUtilsTest {

  @Test
  void encryptsAndDecryptsEvent() throws Exception {
    byte[] key = new byte[32];
    new SecureRandom().nextBytes(key);
    String encodingAesKey = Base64.getEncoder().withoutPadding().encodeToString(key);
    String token = "token";
    String corpId = "corp-id";
    DingTalkEventCryptoUtils cryptoUtils =
        new DingTalkEventCryptoUtils(token, encodingAesKey, corpId);
    long timestamp = System.currentTimeMillis();
    String nonce = "nonce";

    Map<String, String> encrypted = cryptoUtils.getEncryptedMap("success", timestamp, nonce);
    String decrypted =
        cryptoUtils.getDecryptMsg(
            encrypted.get("msg_signature"),
            String.valueOf(timestamp),
            nonce,
            encrypted.get("encrypt"));

    assertThat(decrypted).isEqualTo("success");
  }
}
