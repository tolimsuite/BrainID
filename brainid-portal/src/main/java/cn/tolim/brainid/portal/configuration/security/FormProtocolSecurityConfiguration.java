package cn.tolim.brainid.portal.configuration.security;

import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.FORM_PROTOCOL_SECURITY_FILTER_CHAIN;
import static org.springframework.security.config.http.SessionCreationPolicy.NEVER;

import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.protocol.form.FormAuthorizationService;
import cn.tolim.brainid.protocol.form.RedisFormAuthorizationService;
import cn.tolim.brainid.protocol.form.authentication.FormAuthenticationFailureEventListener;
import cn.tolim.brainid.protocol.form.authentication.FormAuthenticationSuccessEventListener;
import cn.tolim.brainid.protocol.form.configurers.FormAuthorizationServerConfigurer;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.cache.autoconfigure.CacheProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.RequestMatcher;

@AutoConfigureBefore(PortalSecurityConfiguration.class)
@Configuration(proxyBeanMethods = false)
public class FormProtocolSecurityConfiguration extends AbstractSecurityConfiguration {

  @Bean(value = FORM_PROTOCOL_SECURITY_FILTER_CHAIN)
  @RefreshScope
  public SecurityFilterChain formProtocolSecurityFilterChain(HttpSecurity httpSecurity)
      throws Exception {

    httpSecurity
        .getSharedObject(AuthenticationManagerBuilder.class)
        .parentAuthenticationManager(null);

    FormAuthorizationServerConfigurer serverConfigurer =
        new FormAuthorizationServerConfigurer(userAgentParser);
    RequestMatcher endpointsMatcher = serverConfigurer.getEndpointsMatcher();
    httpSecurity
        .securityMatcher(endpointsMatcher)
        .authorizeHttpRequests(authorizeRequests -> authorizeRequests.anyRequest().authenticated())
        .securityContext(securityContext())
        .csrf(withCsrfConfigurerDefaults(endpointsMatcher))
        .headers(withHeadersConfigurerDefaults())
        .cors(withCorsConfigurerDefaults())
        .sessionManagement(configurer -> configurer.sessionCreationPolicy(NEVER))
        .with(serverConfigurer, configurer -> {});
    return httpSecurity.build();
  }

  @Bean
  public ApplicationListener<AuthenticationSuccessEvent> formAuthenticationSuccessEventListener(
      AuditEventPublish auditEventPublish) {
    return new FormAuthenticationSuccessEventListener(auditEventPublish);
  }

  @Bean
  public ApplicationListener<AbstractAuthenticationFailureEvent>
      formAuthenticationFailureEventListener(AuditEventPublish auditEventPublish) {
    return new FormAuthenticationFailureEventListener(auditEventPublish);
  }

  @Bean
  public FormAuthorizationService formAuthorizationService(
      RedisConnectionFactory redisConnectionFactory,
      CacheProperties cacheProperties,
      AutowireCapableBeanFactory beanFactory,
      ApplicationServiceLoader applicationServiceLoader) {
    RedisTemplate<String, String> redisTemplate =
        getStringRedisTemplate(redisConnectionFactory, cacheProperties);
    return new RedisFormAuthorizationService(redisTemplate, beanFactory, applicationServiceLoader);
  }

  public FormProtocolSecurityConfiguration(
      SettingRepository settingRepository, UserAgentParser userAgentParser) {
    super(userAgentParser, settingRepository);
    this.userAgentParser = userAgentParser;
  }

  private final UserAgentParser userAgentParser;
}
