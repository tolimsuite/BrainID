package cn.tolim.brainid.core.message.sms;

import static cn.tolim.brainid.core.context.ContextService.getCodeValidTime;
import static cn.tolim.brainid.core.context.ContextService.getSmsProviderConfig;
import static cn.tolim.brainid.core.message.MsgVariable.EXPIRE_TIME_KEY;
import static cn.tolim.brainid.core.message.MsgVariable.VERIFY_CODE;

import cn.tolim.brainid.communal.entity.setting.config.SmsConfig;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants;
import cn.tolim.brainid.rabbitmq.publisher.BrainIdRabbitMqPublisher;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.JsonUtils;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

@Component
@Slf4j
@RequiredArgsConstructor
public class SmsMsgEventPublish {

  public static final String TEMPLATE_CODE = "template_code";

  public static final String CONTENT = "content";

  public static final String PHONE = "phone";

  public static final String USERNAME = "username";

  private final BrainIdRabbitMqPublisher publisher;

  public void publishVerifyCode(String phone, SmsType type, String code) {
    LinkedHashMap<String, String> parameter = new LinkedHashMap<>(16);
    parameter.put(VERIFY_CODE, code);
    parameter.put(EXPIRE_TIME_KEY, String.valueOf(getCodeValidTime()));
    publish(type, phone, parameter);
  }

  public void publish(SmsType type, String phone, LinkedHashMap<String, String> parameter) {
    if (StringUtils.isBlank(phone)) {
      log.warn(Messages.get("log.core.sms.skipped_empty_phone", type));
      return;
    }
    parameter.put(PHONE, phone);
    SmsConfig smsConfig = getSmsProviderConfig();
    List<SmsConfig.TemplateConfig> templates = smsConfig.getTemplates();
    if (CollectionUtils.isEmpty(templates)) {
      throw new BrainIdException(
          Messages.get("error.core.sms.template_not_configured", type.getDesc()));
    }
    Optional<SmsConfig.TemplateConfig> template =
        templates.stream()
            .filter(item -> type == item.getType())
            .filter(item -> StringUtils.isNotBlank(item.getCode()))
            .findFirst();
    SmsConfig.TemplateConfig templateConfig =
        template.orElseThrow(
            () ->
                new BrainIdException(
                    Messages.get("error.core.sms.template_not_configured", type.getDesc())));
    parameter.put(TEMPLATE_CODE, templateConfig.getCode());
    parameter.put(CONTENT, JsonUtils.writeValueAsString(parameter));
    publisher.publish(RabbitMqConstants.SMS_SEND_ROUTING_KEY, new SmsMsgEvent(type, parameter));
  }
}
