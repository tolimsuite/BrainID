package cn.tolim.brainid.identitysource.dingtalk;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.identitysource.core.client.IdentitySourceClient;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceEventPostProcessor;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceSyncDeptPostProcessor;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceSyncUserPostProcessor;
import cn.tolim.brainid.identitysource.dingtalk.util.DingTalkEventCryptoUtils;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.JsonUtils;
import jakarta.servlet.http.HttpServletRequest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DingTalkIdentitySourceTest {

  private final IdentitySourceClient client = mock(IdentitySourceClient.class);
  private final IdentitySourceSyncUserPostProcessor userPostProcessor =
      mock(IdentitySourceSyncUserPostProcessor.class);
  private final IdentitySourceSyncDeptPostProcessor deptPostProcessor =
      mock(IdentitySourceSyncDeptPostProcessor.class);
  private final IdentitySourceEventPostProcessor eventPostProcessor =
      mock(IdentitySourceEventPostProcessor.class);

  @Test
  void rejectsCallbackWithoutEncryptedPayload() {
    DingTalkIdentitySource source = source("token", aesKey(), "corp-id");
    HttpServletRequest request = mock(HttpServletRequest.class);
    when(request.getParameterMap()).thenReturn(Map.of());

    assertThatThrownBy(() -> source.event(request, "{}"))
        .hasMessage(Messages.get("error.identity_source.dingtalk.invalid_callback"));
  }

  @Test
  void propagatesProcessingFailureForProviderRetry() throws Exception {
    String token = "token";
    String aesKey = aesKey();
    String corpId = "corp-id";
    DingTalkIdentitySource source = source(token, aesKey, corpId);
    doThrow(new IllegalStateException("database down"))
        .when(eventPostProcessor)
        .process(any());
    DingTalkEventCryptoUtils cryptoUtils = new DingTalkEventCryptoUtils(token, aesKey, corpId);
    long timestamp = 1_700_000_000_000L;
    String nonce = "nonce";
    Map<String, String> encrypted =
        cryptoUtils.getEncryptedMap(
            "{\"EventType\":\"user_leave_org\",\"UserId\":[\"external-user\"]}",
            timestamp,
            nonce);
    HttpServletRequest request = mock(HttpServletRequest.class);
    when(request.getParameterMap())
        .thenReturn(
            Map.of(
                "msg_signature", new String[] {encrypted.get("msg_signature")},
                "timestamp", new String[] {String.valueOf(timestamp)},
                "nonce", new String[] {nonce}));

    String body = JsonUtils.writeValueAsString(Map.of("encrypt", encrypted.get("encrypt")));

    assertThatThrownBy(() -> source.event(request, body))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("database down");
  }

  private DingTalkIdentitySource source(String token, String aesKey, String corpId) {
    DingTalkConfig config = new DingTalkConfig();
    config.setToken(token);
    config.setAesKey(aesKey);
    config.setAppKey(corpId);
    return new DingTalkIdentitySource(
        "source-id", "DingTalk", config, client, userPostProcessor, deptPostProcessor,
        eventPostProcessor);
  }

  private String aesKey() {
    byte[] key = new byte[32];
    new SecureRandom().nextBytes(key);
    return Base64.getEncoder().withoutPadding().encodeToString(key);
  }
}
