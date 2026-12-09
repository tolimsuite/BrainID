package cn.tolim.brainid.support.autoconfiguration;

import cn.tolim.brainid.support.web.useragent.DefaultUserAgentParser;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@EnableConfigurationProperties(SupportProperties.class)
public class SupportAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean
  public UserAgentParser userAgentParser() {
    return new DefaultUserAgentParser();
  }
}
