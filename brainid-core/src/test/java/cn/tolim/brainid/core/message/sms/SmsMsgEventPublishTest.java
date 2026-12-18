package cn.tolim.brainid.core.message.sms;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verifyNoInteractions;

import cn.tolim.brainid.communal.entity.setting.config.SmsConfig;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.core.context.ContextService;
import cn.tolim.brainid.rabbitmq.publisher.BrainIdRabbitMqPublisher;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.JsonUtils;
import java.util.LinkedHashMap;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class SmsMsgEventPublishTest {

  private final BrainIdRabbitMqPublisher publisher = mock(BrainIdRabbitMqPublisher.class);

  private final SmsMsgEventPublish smsMsgEventPublish = new SmsMsgEventPublish(publisher);

  @Test
  void rejectsTemplateEntriesWithABlankCode() {
    SmsConfig config = new SmsConfig();
    SmsConfig.TemplateConfig template = new SmsConfig.TemplateConfig();
    template.setType(SmsType.UPDATE_PASSWORD);
    template.setCode(" ");
    config.setTemplates(List.of(template));
    try (MockedStatic<ContextService> contextService = mockStatic(ContextService.class)) {
      contextService.when(ContextService::getSmsProviderConfig).thenReturn(config);

      assertThatThrownBy(
              () ->
                  smsMsgEventPublish.publish(
                      SmsType.UPDATE_PASSWORD,
                      "13800138000",
                      new LinkedHashMap<>()))
          .isInstanceOf(BrainIdException.class)
          .hasMessage(
              Messages.get(
                  "error.core.sms.template_not_configured", SmsType.UPDATE_PASSWORD.getDesc()));
    }
    verifyNoInteractions(publisher);
  }

  @Test
  void roundTripsTheRabbitMqSmsPayload() {
    LinkedHashMap<String, String> parameter = new LinkedHashMap<>();
    parameter.put("verify_code", "123456");
    parameter.put("phone", "13800138000");
    SmsMsgEvent message = new SmsMsgEvent(SmsType.LOGIN, parameter);

    String payload = JsonUtils.writeValueAsString(message);

    assertThat(JsonUtils.readValue(payload, SmsMsgEvent.class)).isEqualTo(message);
  }
}
