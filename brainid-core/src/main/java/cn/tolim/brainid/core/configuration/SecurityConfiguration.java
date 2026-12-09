package cn.tolim.brainid.core.configuration;

import cn.tolim.brainid.core.security.access.SecurityAccessExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SecurityConfiguration {

  @Bean(name = "sae")
  public SecurityAccessExpression securityAccessExpression() {
    return new SecurityAccessExpression();
  }
}
