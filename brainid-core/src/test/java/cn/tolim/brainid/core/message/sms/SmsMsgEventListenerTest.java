package cn.tolim.brainid.core.message.sms;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.message.SmsSendRecordEntity;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.communal.exception.SmsMessageSendException;
import cn.tolim.brainid.communal.message.enums.SmsProvider;
import cn.tolim.brainid.communal.message.sms.SendSmsRequest;
import cn.tolim.brainid.communal.message.sms.SmsProviderSend;
import cn.tolim.brainid.communal.message.sms.SmsResponse;
import cn.tolim.brainid.communal.repository.message.SmsSendRecordRepository;
import cn.tolim.brainid.support.util.JsonUtils;
import java.util.LinkedHashMap;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class SmsMsgEventListenerTest {

  private final SmsProviderSend smsProviderSend = mock(SmsProviderSend.class);
  private final SmsSendRecordRepository smsSendRecordRepository =
      mock(SmsSendRecordRepository.class);
  private final SmsMsgEventListener listener =
      new SmsMsgEventListener(smsProviderSend, smsSendRecordRepository);

  @Test
  void savesSuccessfulRecordWhenSmsWasSent() {
    when(smsProviderSend.send(any(SendSmsRequest.class)))
        .thenReturn(new SmsResponse("OK", true, SmsProvider.ALIYUN));

    listener.onMessage(JsonUtils.writeValueAsString(event()));

    ArgumentCaptor<SmsSendRecordEntity> recordCaptor =
        ArgumentCaptor.forClass(SmsSendRecordEntity.class);
    verify(smsSendRecordRepository).save(recordCaptor.capture());
    assertThat(recordCaptor.getValue().getSuccess()).isTrue();
    assertThat(recordCaptor.getValue().getPhone()).isEqualTo("13800138000");
    assertThat(recordCaptor.getValue().getType()).isEqualTo(SmsType.LOGIN);
  }

  @Test
  void savesFailedRecordAndThrowsWhenProviderReportsFailure() {
    when(smsProviderSend.send(any(SendSmsRequest.class)))
        .thenReturn(new SmsResponse("failed", false, SmsProvider.ALIYUN));

    assertThatThrownBy(() -> listener.onMessage(JsonUtils.writeValueAsString(event())))
        .isInstanceOf(SmsMessageSendException.class);

    ArgumentCaptor<SmsSendRecordEntity> recordCaptor =
        ArgumentCaptor.forClass(SmsSendRecordEntity.class);
    verify(smsSendRecordRepository).save(recordCaptor.capture());
    assertThat(recordCaptor.getValue().getSuccess()).isFalse();
    assertThat(recordCaptor.getValue().getPhone()).isEqualTo("13800138000");
    assertThat(recordCaptor.getValue().getType()).isEqualTo(SmsType.LOGIN);
  }

  @Test
  void throwsWhenProviderReturnsNoResponse() {
    when(smsProviderSend.send(any(SendSmsRequest.class))).thenReturn(null);

    assertThatThrownBy(() -> listener.onMessage(JsonUtils.writeValueAsString(event())))
        .isInstanceOf(SmsMessageSendException.class);

    verify(smsSendRecordRepository, never()).save(any());
  }

  private static SmsMsgEvent event() {
    LinkedHashMap<String, String> parameter = new LinkedHashMap<>();
    parameter.put(SmsMsgEventPublish.PHONE, "13800138000");
    parameter.put(SmsMsgEventPublish.TEMPLATE_CODE, "SMS_123");
    parameter.put(SmsMsgEventPublish.CONTENT, "{\"verify_code\":\"123456\"}");
    parameter.put("verify_code", "123456");
    return new SmsMsgEvent(SmsType.LOGIN, parameter);
  }
}
