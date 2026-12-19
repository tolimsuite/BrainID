package cn.tolim.brainid.core.message.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.message.MailSendRecordEntity;
import cn.tolim.brainid.communal.enums.Language;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.exception.MailMessageSendException;
import cn.tolim.brainid.communal.message.enums.MailProvider;
import cn.tolim.brainid.communal.message.mail.MailProviderSend;
import cn.tolim.brainid.communal.message.mail.SendMailRequest;
import cn.tolim.brainid.communal.repository.message.MailSendRecordRepository;
import cn.tolim.brainid.support.util.JsonUtils;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class MailMsgEventListenerTest {

  private final MailProviderSend mailProviderSend = mock(MailProviderSend.class);
  private final MailSendRecordRepository mailSendRecordRepository =
      mock(MailSendRecordRepository.class);
  private final RedisTemplate<Object, Object> redisTemplate = mock(RedisTemplate.class);
  private final ValueOperations<Object, Object> valueOperations = mock(ValueOperations.class);
  private final MailSendProperties mailSendProperties = new MailSendProperties();

  @BeforeEach
  void setUp() {
    mailSendProperties.setSendIntervalMillis(0);
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    when(valueOperations.get(anyString())).thenReturn(null);
    when(mailProviderSend.getProvider()).thenReturn(MailProvider.CUSTOMIZE);
  }

  @Test
  void savesSuccessfulRecordWhenMailWasDelivered() {
    MailMsgEventListener listener = listener();

    listener.onMessage(JsonUtils.writeValueAsString(event()));

    ArgumentCaptor<MailSendRecordEntity> recordCaptor =
        ArgumentCaptor.forClass(MailSendRecordEntity.class);
    verify(mailSendRecordRepository).save(recordCaptor.capture());
    assertThat(recordCaptor.getValue().getSuccess()).isTrue();
    assertThat(recordCaptor.getValue().getReceiver()).isEqualTo("alice@example.com");
  }

  @Test
  void savesFailedRecordAndPropagatesWhenDeliveryFails() {
    doThrow(new MailMessageSendException("451 Internal server error"))
        .when(mailProviderSend)
        .sendMailHtml(any(SendMailRequest.class));
    MailMsgEventListener listener = listener();

    assertThatThrownBy(() -> listener.onMessage(JsonUtils.writeValueAsString(event())))
        .isInstanceOf(MailMessageSendException.class)
        .hasMessage("451 Internal server error");

    ArgumentCaptor<MailSendRecordEntity> recordCaptor =
        ArgumentCaptor.forClass(MailSendRecordEntity.class);
    verify(mailSendRecordRepository).save(recordCaptor.capture());
    assertThat(recordCaptor.getValue().getSuccess()).isFalse();
    assertThat(recordCaptor.getValue().getReceiver()).isEqualTo("alice@example.com");
  }

  private MailMsgEventListener listener() {
    return new MailMsgEventListener(
        mailProviderSend, mailSendRecordRepository, redisTemplate, mailSendProperties);
  }

  private static MailMsgEvent event() {
    Map<String, Object> parameters = new HashMap<>();
    parameters.put("password", "new-password");
    parameters.put("time", "2026-12-18 17:50:00");
    parameters.put("client_name", "BrainID");
    parameters.put("client_description", "BrainID platform");
    parameters.put("user_email", "alice@example.com");
    return new MailMsgEvent(
        MailType.RESET_PASSWORD_CONFIRM, "alice@example.com", parameters, Language.EN);
  }
}
