package cn.tolim.brainid.communal.i18n;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.LocaleResolver;

@Configuration
public class LocaleConfiguration {

  @Bean
  public LocaleResolver localeResolver() {
    return new BrainIdLocaleResolver();
  }

  @Bean
  public FilterRegistrationBean<BrainIdLocaleContextFilter> localeContextFilter(
      LocaleResolver localeResolver) {
    FilterRegistrationBean<BrainIdLocaleContextFilter> registration =
        new FilterRegistrationBean<>(new BrainIdLocaleContextFilter(localeResolver));
    registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
    return registration;
  }
}
