package cn.tolim.brainid.core.configuration;

import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.MAIL_PROVIDER_SEND;
import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.MAIL_TASK_EXECUTOR;
import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.SMS_PROVIDER_SEND;
import static cn.tolim.brainid.core.context.ContextService.getMailProviderConfig;
import static cn.tolim.brainid.core.context.ContextService.getSmsProviderConfig;

import cn.tolim.brainid.communal.entity.setting.config.SmsConfig;
import cn.tolim.brainid.communal.message.mail.DefaultMailProviderSendImpl;
import cn.tolim.brainid.communal.message.mail.MailNoneProviderSend;
import cn.tolim.brainid.communal.message.mail.MailProviderConfig;
import cn.tolim.brainid.communal.message.mail.MailProviderSend;
import cn.tolim.brainid.communal.message.sms.SmsNoneProviderSend;
import cn.tolim.brainid.communal.message.sms.SmsProviderSend;
import cn.tolim.brainid.communal.message.sms.SmsSendProviderFactory;
import cn.tolim.brainid.core.message.mail.MailSendProperties;
import cn.tolim.brainid.support.trace.MdcThreadPoolTaskExecutor;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(MailSendProperties.class)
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
  public MailProviderSend mailProviderSend(MailSendProperties mailSendProperties) {

    MailProviderConfig config = getMailProviderConfig();
    if (Objects.isNull(config)) {
      return new MailNoneProviderSend();
    }
    return new DefaultMailProviderSendImpl(
        config, mailSendProperties.getMaxAttempts(), mailSendProperties.getRetryBackoffMillis());
  }

  @Bean(name = MAIL_TASK_EXECUTOR)
  public MdcThreadPoolTaskExecutor mailTaskExecutor() {
    MdcThreadPoolTaskExecutor executor =
        MdcThreadPoolTaskExecutor.newWithInheritedMdc(1, 1, 1, TimeUnit.MINUTES, 1000);
    executor.setThreadNamePrefix("mail-");
    executor.setWaitForTasksToCompleteOnShutdown(true);
    executor.setAwaitTerminationSeconds(30);
    return executor;
  }
}
