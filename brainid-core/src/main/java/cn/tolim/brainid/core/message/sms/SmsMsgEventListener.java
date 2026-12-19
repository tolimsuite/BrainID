package cn.tolim.brainid.core.message.sms;

import cn.tolim.brainid.communal.entity.message.SmsSendRecordEntity;
import cn.tolim.brainid.communal.enums.MessageCategory;
import cn.tolim.brainid.communal.exception.SmsMessageSendException;
import cn.tolim.brainid.communal.message.sms.SendSmsRequest;
import cn.tolim.brainid.communal.message.sms.SmsProviderSend;
import cn.tolim.brainid.communal.message.sms.SmsResponse;
import cn.tolim.brainid.communal.repository.message.SmsSendRecordRepository;
import cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.JsonUtils;
import java.time.LocalDateTime;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class SmsMsgEventListener {

  private final Logger logger = LoggerFactory.getLogger(SmsMsgEventListener.class);

  private final SmsProviderSend smsProviderSend;
  private final SmsSendRecordRepository smsSendRecordRepository;

  public SmsMsgEventListener(
      SmsProviderSend smsProviderSend, SmsSendRecordRepository smsSendRecordRepository) {
    this.smsProviderSend = smsProviderSend;
    this.smsSendRecordRepository = smsSendRecordRepository;
  }

  @RabbitListener(queues = RabbitMqConstants.SMS_SEND_QUEUE)
  public void onMessage(String payload) {
    SmsMsgEvent event = JsonUtils.readValue(payload, SmsMsgEvent.class);
    SendSmsRequest smsParam = new SendSmsRequest();
    try {
      smsParam.setPhone(event.parameter().get(SmsMsgEventPublish.PHONE));
      smsParam.setTemplate(event.parameter().get(SmsMsgEventPublish.TEMPLATE_CODE));
      String content = event.parameter().get(SmsMsgEventPublish.CONTENT);
      event.parameter().remove(SmsMsgEventPublish.PHONE);
      event.parameter().remove(SmsMsgEventPublish.TEMPLATE_CODE);
      event.parameter().remove(SmsMsgEventPublish.CONTENT);
      smsParam.setParameters(event.parameter());

      SmsResponse response = smsProviderSend.send(smsParam);
      if (Objects.isNull(response)) {
        logger.error(Messages.get("log.core.sms.no_response", event.type()));
        throw new SmsMessageSendException();
      }
      SmsSendRecordEntity record =
          new SmsSendRecordEntity()
              .setContent(content)
              .setResult(response.getMessage())
              .setSuccess(response.getSuccess())
              .setSendTime(LocalDateTime.now())
              .setProvider(response.getProvider())
              .setCategory(MessageCategory.CODE)
              .setType(event.type())
              .setPhone(smsParam.getPhone());
      record.setRemark(JsonUtils.writeValueAsString(response));
      smsSendRecordRepository.save(record);
      if (!response.getSuccess()) {
        logger.error(
            Messages.get("log.core.sms.send_failed", event.type(), response.getProvider()));
        throw new SmsMessageSendException();
      }
    } catch (SmsMessageSendException e) {
      throw e;
    } catch (Exception e) {
      logger.error(Messages.get("log.core.sms.send_exception", event.type()), e);
      throw new SmsMessageSendException(e);
    }
  }
}
