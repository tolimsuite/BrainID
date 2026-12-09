package cn.tolim.brainid.core.configuration;

import static cn.tolim.brainid.support.constant.BrainIdConstants.SYSTEM_DEFAULT_USER_NAME;

import cn.tolim.brainid.support.security.util.SecurityUtils;
import java.util.Optional;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(basePackages = "cn.tolim.brainid")
@EntityScan(basePackages = "cn.tolim.brainid")
@EnableJpaAuditing
public class JpaConfiguration {

  @Bean
  public AuditorAware<String> auditorAware() {
    return () ->
        Optional.of(
            SecurityUtils.isAuthenticated()
                ? SecurityUtils.getCurrentUserId()
                : SYSTEM_DEFAULT_USER_NAME);
  }
}