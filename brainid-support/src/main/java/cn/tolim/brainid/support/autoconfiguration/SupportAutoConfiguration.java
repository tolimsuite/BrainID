package cn.tolim.brainid.support.autoconfiguration;

import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.lock.ExecutorLockRenewalScheduler;
import cn.tolim.brainid.support.lock.LockRenewalScheduler;
import cn.tolim.brainid.support.task.TaskSchedulerRegistrarHelp;
import cn.tolim.brainid.support.web.useragent.DefaultUserAgentParser;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.EnableScheduling;

@AutoConfiguration
@EnableScheduling
@EnableConfigurationProperties(SupportProperties.class)
public class SupportAutoConfiguration implements ApplicationContextAware {

  @Override
  public void setApplicationContext(ApplicationContext applicationContext) {
    ApplicationContextHelp.setApplicationContext(applicationContext);
  }

  @Bean
  @ConditionalOnMissingBean
  public UserAgentParser userAgentParser() {
    return new DefaultUserAgentParser();
  }

  @Bean
  @ConditionalOnMissingBean
  public TaskSchedulerRegistrarHelp taskSchedulerRegistrarHelp(TaskScheduler taskScheduler) {
    return new TaskSchedulerRegistrarHelp(taskScheduler);
  }

  @Bean
  @ConditionalOnMissingBean
  public LockRenewalScheduler lockRenewalScheduler() {
    return new ExecutorLockRenewalScheduler();
  }
}
