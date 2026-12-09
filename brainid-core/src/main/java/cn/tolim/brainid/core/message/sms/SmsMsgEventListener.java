package cn.tolim.brainid.core.message.sms;

import cn.tolim.brainid.communal.entity.message.SmsSendRecordEntity;
import cn.tolim.brainid.communal.enums.MessageCategory;
import cn.tolim.brainid.communal.exception.SmsMessageSendException;
import cn.tolim.brainid.communal.message.sms.SendSmsRequest;
import cn.tolim.brainid.communal.message.sms.SmsProviderSend;
import cn.tolim.brainid.communal.message.sms.SmsResponse;
import cn.tolim.brainid.communal.repository.message.SmsSendRecordRepository;
import cn.tolim.brainid.support.util.JsonUtils;
import java.time.LocalDateTime;
import java.util.Objects;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Async
@Component
public class SmsMsgEventListener implements ApplicationListener<SmsMsgEvent> {

  private final Logger logger = LoggerFactory.getLogger(SmsMsgEventListener.class);

  private final SmsProviderSend smsProviderSend;
  private final SmsSendRecordRepository smsSendRecordRepository;

  public SmsMsgEventListener(
      SmsProviderSend smsProviderSend, SmsSendRecordRepository smsSendRecordRepository) {
    this.smsProviderSend = smsProviderSend;
    this.smsSendRecordRepository = smsSendRecordRepository;
  }

  @Override
  public void onApplicationEvent(@NonNull SmsMsgEvent event) {
    SendSmsRequest smsParam = new SendSmsRequest();
    try {
      smsParam.setPhone(event.getParameter().get(SmsMsgEventPublish.PHONE));
      smsParam.setTemplate(event.getParameter().get(SmsMsgEventPublish.TEMPLATE_CODE));
      String content = event.getParameter().get(SmsMsgEventPublish.CONTENT);
      event.getParameter().remove(SmsMsgEventPublish.PHONE);
      event.getParameter().remove(SmsMsgEventPublish.TEMPLATE_CODE);
      event.getParameter().remove(SmsMsgEventPublish.CONTENT);
      smsParam.setParameters(event.getParameter());

      SmsResponse response = smsProviderSend.send(smsParam);
      if (Objects.isNull(response)) {
        logger.error("SMS provider returned no response for type {}", event.getType());
        return;
      }
      SmsSendRecordEntity record =
          new SmsSendRecordEntity()
              .setContent(content)
              .setResult(response.getMessage())
              .setSuccess(response.getSuccess())
              .setSendTime(LocalDateTime.now())
              .setProvider(response.getProvider())
              .setCategory(MessageCategory.CODE)
              .setType(event.getType())
              .setPhone(smsParam.getPhone());
      record.setRemark(JsonUtils.writeValueAsString(response));
      if (!response.getSuccess()) {
        logger.error("SMS send failed for type {} via {}", event.getType(), response.getProvider());
      }
      smsSendRecordRepository.save(record);
    } catch (Exception e) {
      logger.error("Failed to send SMS for type {}", event.getType(), e);
      throw new SmsMessageSendException(e);
    }
  }
}
