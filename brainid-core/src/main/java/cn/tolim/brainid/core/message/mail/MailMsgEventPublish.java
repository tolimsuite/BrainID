package cn.tolim.brainid.core.message.mail;

import static cn.tolim.brainid.core.context.ContextService.getCodeValidTime;
import static cn.tolim.brainid.core.context.ContextService.getMailProviderConfig;
import static cn.tolim.brainid.core.message.MsgVariable.CLIENT_DESCRIPTION;
import static cn.tolim.brainid.core.message.MsgVariable.CLIENT_NAME;
import static cn.tolim.brainid.core.message.MsgVariable.EXPIRE_TIME_KEY;
import static cn.tolim.brainid.core.message.MsgVariable.TIME;
import static cn.tolim.brainid.core.message.MsgVariable.USER_EMAIL;
import static cn.tolim.brainid.core.message.MsgVariable.VERIFY_CODE;
import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_DATE_TIME_FORMATTER;

import cn.tolim.brainid.communal.enums.Language;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.message.mail.MailProviderConfig;
import cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants;
import cn.tolim.brainid.rabbitmq.publisher.BrainIdRabbitMqPublisher;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
public class MailMsgEventPublish {

  private final BrainIdRabbitMqPublisher publisher;

  public void publishVerifyCode(String receiver, MailType type, String verifyCode) {
    publishVerifyCode(receiver, type, verifyCode, null);
  }

  public void publishVerifyCode(
      String receiver, MailType type, String verifyCode, Language language) {
    HashMap<String, Object> parameter = new HashMap<>(16);
    parameter.put(VERIFY_CODE, verifyCode);
    parameter.put(EXPIRE_TIME_KEY, getCodeValidTime());
    publish(type, receiver, parameter, language);
  }

  public void publish(MailType type, String receiver, Map<String, Object> parameter) {
    publish(type, receiver, parameter, null);
  }

  public void publish(
      MailType type, String receiver, Map<String, Object> parameter, Language language) {
    MailProviderConfig config = getMailProviderConfig();
    if (Objects.isNull(config)) {
      throw new BrainIdException(Messages.get("error.core.mail.not_configured"));
    }
    if (StringUtils.isBlank(receiver)) {
      log.warn(Messages.get("log.core.mail.skipped_empty_receiver", type));
      return;
    }
    Language resolvedLanguage = resolveLanguage(language, config);
    parameter.put(TIME, LocalDateTime.now().format(DEFAULT_DATE_TIME_FORMATTER));
    parameter.put(CLIENT_NAME, "BrainID");
    parameter.put(
        CLIENT_DESCRIPTION, "BrainID enterprise identity and access management platform.");
    parameter.put(USER_EMAIL, receiver);
    publisher.publish(
        RabbitMqConstants.MAIL_SEND_ROUTING_KEY,
        new MailMsgEvent(type, receiver, parameter, resolvedLanguage));
  }

  static Language resolveLanguage(Language requested, MailProviderConfig config) {
    if (requested != null) {
      return requested;
    }
    return config == null || config.getLanguage() == null ? Language.ZH : config.getLanguage();
  }
}
