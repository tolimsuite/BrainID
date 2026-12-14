package cn.tolim.brainid.identitysource.feishu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import cn.tolim.brainid.identitysource.core.client.IdentitySourceClient;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceEventPostProcessor;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceSyncDeptPostProcessor;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceSyncUserPostProcessor;
import cn.tolim.brainid.support.crypto.CryptoFacade;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.JsonUtils;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FieShuIdentitySourceTest {

  private final IdentitySourceClient client = mock(IdentitySourceClient.class);
  private final IdentitySourceSyncUserPostProcessor userPostProcessor =
      mock(IdentitySourceSyncUserPostProcessor.class);
  private final IdentitySourceSyncDeptPostProcessor deptPostProcessor =
      mock(IdentitySourceSyncDeptPostProcessor.class);
  private final IdentitySourceEventPostProcessor eventPostProcessor =
      mock(IdentitySourceEventPostProcessor.class);

  @Test
  void rejectsCallbackWithoutEncryptedPayload() {
    FieShuIdentitySource source = source();

    assertThatThrownBy(() -> source.event(null, "{}"))
        .hasMessage(Messages.get("error.identity_source.feishu.invalid_callback"));
  }

  @Test
  void propagatesProcessingFailureForProviderRetry() throws Exception {
    FieShuIdentitySource source = source();
    doThrow(new IllegalStateException("database down"))
        .when(eventPostProcessor)
        .process(any());
    String payload =
        encrypt(
            "{\"token\":\"verification-token\",\"type\":\"contact.user.deleted_v3\","
                + "\"event\":{\"object\":{\"user_id\":\"external-user\"}}}",
            "encrypt-key");
    String body = JsonUtils.writeValueAsString(Map.of("encrypt", payload));

    assertThatThrownBy(() -> source.event(null, body))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("database down");
  }

  @Test
  void returnsEmptyResponseForBusinessEvent() throws Exception {
    FieShuIdentitySource source = source();
    String payload =
        encrypt(
            "{\"token\":\"verification-token\",\"type\":\"contact.user.deleted_v3\","
                + "\"event\":{\"object\":{\"user_id\":\"external-user\"}}}",
            "encrypt-key");
    String body = JsonUtils.writeValueAsString(Map.of("encrypt", payload));

    assertThat(source.event(null, body)).isEqualTo(Map.of());
    verify(eventPostProcessor).process(any());
  }

  private FieShuIdentitySource source() {
    FeiShuConfig config = new FeiShuConfig();
    config.setEncryptKey("encrypt-key");
    config.setVerificationToken("verification-token");
    return new FieShuIdentitySource(
        "source-id", "Feishu", config, client, userPostProcessor, deptPostProcessor,
        eventPostProcessor);
  }

  private String encrypt(String plaintext, String key) throws Exception {
    byte[] plaintextBytes = plaintext.getBytes(StandardCharsets.UTF_8);
    int padding = 16 - plaintextBytes.length % 16;
    byte[] padded = new byte[plaintextBytes.length + padding];
    System.arraycopy(plaintextBytes, 0, padded, 0, plaintextBytes.length);
    for (int index = plaintextBytes.length; index < padded.length; index++) {
      padded[index] = (byte) padding;
    }
    byte[] iv = new byte[16];
    byte[] ciphertext =
        CryptoFacade.aesCbcEncrypt(
            CryptoFacade.sha256(key.getBytes(StandardCharsets.UTF_8)), iv, padded);
    byte[] payload = new byte[iv.length + ciphertext.length];
    System.arraycopy(iv, 0, payload, 0, iv.length);
    System.arraycopy(ciphertext, 0, payload, iv.length, ciphertext.length);
    return Base64.getEncoder().encodeToString(payload);
  }
}
