package cn.tolim.brainid.portal.configuration.security;

import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.JWT_PROTOCOL_SECURITY_FILTER_CHAIN;
import static org.springframework.security.config.http.SessionCreationPolicy.NEVER;

import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.protocol.jwt.JwtAuthorizationService;
import cn.tolim.brainid.protocol.jwt.RedisJwtAuthorizationService;
import cn.tolim.brainid.protocol.jwt.authentication.JwtAuthenticationFailureEventListener;
import cn.tolim.brainid.protocol.jwt.authentication.JwtAuthenticationSuccessEventListener;
import cn.tolim.brainid.protocol.jwt.configurers.JwtAuthorizationServerConfigurer;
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
public class JwtProtocolSecurityConfiguration extends AbstractSecurityConfiguration {

  @Bean(value = JWT_PROTOCOL_SECURITY_FILTER_CHAIN)
  @RefreshScope
  public SecurityFilterChain jwtProtocolSecurityFilterChain(HttpSecurity httpSecurity)
      throws Exception {

    httpSecurity
        .getSharedObject(AuthenticationManagerBuilder.class)
        .parentAuthenticationManager(null);

    JwtAuthorizationServerConfigurer serverConfigurer =
        new JwtAuthorizationServerConfigurer(userAgentParser);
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
  public ApplicationListener<AuthenticationSuccessEvent> jwtAuthenticationSuccessEventListener(
      AuditEventPublish auditEventPublish) {
    return new JwtAuthenticationSuccessEventListener(auditEventPublish);
  }

  @Bean
  public ApplicationListener<AbstractAuthenticationFailureEvent>
      jwtAuthenticationFailureEventListener(AuditEventPublish auditEventPublish) {
    return new JwtAuthenticationFailureEventListener(auditEventPublish);
  }

  @Bean
  public JwtAuthorizationService jwtAuthorizationService(
      RedisConnectionFactory redisConnectionFactory,
      CacheProperties cacheProperties,
      AutowireCapableBeanFactory beanFactory,
      ApplicationServiceLoader applicationServiceLoader) {
    RedisTemplate<String, String> redisTemplate =
        getStringRedisTemplate(redisConnectionFactory, cacheProperties);
    return new RedisJwtAuthorizationService(redisTemplate, beanFactory, applicationServiceLoader);
  }

  private final UserAgentParser userAgentParser;

  public JwtProtocolSecurityConfiguration(
      SettingRepository settingRepository, UserAgentParser userAgentParser) {
    super(userAgentParser, settingRepository);
    this.userAgentParser = userAgentParser;
  }
}
