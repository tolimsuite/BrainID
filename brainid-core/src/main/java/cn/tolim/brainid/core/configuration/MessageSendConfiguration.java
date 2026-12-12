package cn.tolim.brainid.core.configuration;

import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.MAIL_PROVIDER_SEND;
import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.SMS_PROVIDER_SEND;
import static cn.tolim.brainid.core.context.ContextService.getMailProviderConfig;
import static cn.tolim.brainid.core.context.ContextService.getSmsProviderConfig;
import static org.springframework.boot.autoconfigure.task.TaskExecutionAutoConfiguration.APPLICATION_TASK_EXECUTOR_BEAN_NAME;

import cn.tolim.brainid.communal.entity.setting.config.SmsConfig;
import cn.tolim.brainid.communal.message.mail.DefaultMailProviderSendImpl;
import cn.tolim.brainid.communal.message.mail.MailNoneProviderSend;
import cn.tolim.brainid.communal.message.mail.MailProviderConfig;
import cn.tolim.brainid.communal.message.mail.MailProviderSend;
import cn.tolim.brainid.communal.message.sms.SmsNoneProviderSend;
import cn.tolim.brainid.communal.message.sms.SmsProviderSend;
import cn.tolim.brainid.communal.message.sms.SmsSendProviderFactory;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;

@Configuration
public class MessageSendConfiguration {

  @Bean(SMS_PROVIDER_SEND)
  @RefreshScope
  public SmsProviderSend smsProviderSend() {

    SmsConfig config = getSmsProviderConfig();
    if (Objects.isNull(config.getConfig())) {
      return new SmsNoneProviderSend();
    }
    return SmsSendProviderFactory.newInstance(config.getConfig());
  }

  @Bean(MAIL_PROVIDER_SEND)
  @RefreshScope
  public MailProviderSend mailProviderSend(
      @Qualifier(value = APPLICATION_TASK_EXECUTOR_BEAN_NAME) TaskExecutor taskExecutor) {

    MailProviderConfig config = getMailProviderConfig();
    if (Objects.isNull(config)) {
      return new MailNoneProviderSend();
    }
    return new DefaultMailProviderSendImpl(config, taskExecutor);
  }
}
