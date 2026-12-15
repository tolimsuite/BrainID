package cn.tolim.brainid.portal.configuration.security;

import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.CAS_PROTOCOL_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_P3_SERVICE_VALIDATE_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_LOGOUT_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_P3_PROXY_VALIDATE_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_PROXY_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_PROXY_VALIDATE_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_SERVICE_VALIDATE_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_VALIDATE_PATH;
import static org.springframework.security.config.http.SessionCreationPolicy.NEVER;

import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.communal.repository.app.AppCasConfigRepository;
import cn.tolim.brainid.protocol.cas.CasOpenApiCustomizer;
import cn.tolim.brainid.protocol.cas.CasServiceRegistry;
import cn.tolim.brainid.protocol.cas.CasProxyCallback;
import cn.tolim.brainid.protocol.cas.CasTicketService;
import cn.tolim.brainid.protocol.cas.RedisCasTicketService;
import cn.tolim.brainid.protocol.cas.RestClientCasProxyCallback;
import cn.tolim.brainid.protocol.cas.configurers.CasAuthorizationServerConfigurer;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.cache.autoconfigure.CacheProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

@AutoConfigureBefore(PortalSecurityConfiguration.class)
@Configuration(proxyBeanMethods = false)
public class CasProtocolSecurityConfiguration extends AbstractSecurityConfiguration {

  @Bean(value = CAS_PROTOCOL_SECURITY_FILTER_CHAIN)
  @RefreshScope
  public SecurityFilterChain casProtocolSecurityFilterChain(HttpSecurity httpSecurity)
      throws Exception {
    httpSecurity.getSharedObject(AuthenticationManagerBuilder.class).parentAuthenticationManager(null);
    CasAuthorizationServerConfigurer serverConfigurer =
        new CasAuthorizationServerConfigurer(userAgentParser);
    RequestMatcher endpointsMatcher = serverConfigurer.getEndpointsMatcher();
    httpSecurity
        .securityMatcher(endpointsMatcher)
        .authorizeHttpRequests(
            authorize ->
                authorize
                    .requestMatchers(
                        PathPatternRequestMatcher.pathPattern(
                            org.springframework.http.HttpMethod.GET, CAS_SERVICE_VALIDATE_PATH),
                        PathPatternRequestMatcher.pathPattern(
                            org.springframework.http.HttpMethod.POST, CAS_SERVICE_VALIDATE_PATH),
                        PathPatternRequestMatcher.pathPattern(
                            org.springframework.http.HttpMethod.GET,
                            CAS_P3_SERVICE_VALIDATE_PATH),
                        PathPatternRequestMatcher.pathPattern(
                            org.springframework.http.HttpMethod.POST,
                            CAS_P3_SERVICE_VALIDATE_PATH),
                        PathPatternRequestMatcher.pathPattern(
                            org.springframework.http.HttpMethod.GET, CAS_VALIDATE_PATH),
                        PathPatternRequestMatcher.pathPattern(
                            org.springframework.http.HttpMethod.POST, CAS_VALIDATE_PATH),
                        PathPatternRequestMatcher.pathPattern(
                            org.springframework.http.HttpMethod.GET, CAS_PROXY_PATH),
                        PathPatternRequestMatcher.pathPattern(
                            org.springframework.http.HttpMethod.POST, CAS_PROXY_PATH),
                        PathPatternRequestMatcher.pathPattern(
                            org.springframework.http.HttpMethod.GET, CAS_PROXY_VALIDATE_PATH),
                        PathPatternRequestMatcher.pathPattern(
                            org.springframework.http.HttpMethod.POST, CAS_PROXY_VALIDATE_PATH),
                        PathPatternRequestMatcher.pathPattern(
                            org.springframework.http.HttpMethod.GET,
                            CAS_P3_PROXY_VALIDATE_PATH),
                        PathPatternRequestMatcher.pathPattern(
                            org.springframework.http.HttpMethod.POST,
                            CAS_P3_PROXY_VALIDATE_PATH),
                        PathPatternRequestMatcher.pathPattern(
                            org.springframework.http.HttpMethod.GET, CAS_LOGOUT_PATH),
                        PathPatternRequestMatcher.pathPattern(
                            org.springframework.http.HttpMethod.POST, CAS_LOGOUT_PATH))
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        .securityContext(securityContext())
        .csrf(withCsrfConfigurerDefaults(endpointsMatcher))
        .headers(withHeadersConfigurerDefaults())
        .cors(withCorsConfigurerDefaults())
        .sessionManagement(configurer -> configurer.sessionCreationPolicy(NEVER))
        .with(serverConfigurer, configurer -> {});
    return httpSecurity.build();
  }

  @Bean
  public CasTicketService casTicketService(
      RedisConnectionFactory redisConnectionFactory, CacheProperties cacheProperties) {
    RedisTemplate<String, String> redisTemplate =
        getStringRedisTemplate(redisConnectionFactory, cacheProperties);
    return new RedisCasTicketService(redisTemplate);
  }

  @Bean
  public CasProxyCallback casProxyCallback() {
    return new RestClientCasProxyCallback();
  }

  @Bean
  public CasServiceRegistry casServiceRegistry(AppCasConfigRepository appCasConfigRepository) {
    return serviceUrl ->
        serviceUrl != null
            && appCasConfigRepository.findAll().stream()
                .filter(config -> config.getServiceUrls() != null)
                .flatMap(config -> config.getServiceUrls().stream())
                .anyMatch(serviceUrl::equals);
  }

  @Bean
  public CasOpenApiCustomizer casOpenApiCustomizer() {
    return new CasOpenApiCustomizer();
  }

  public CasProtocolSecurityConfiguration(
      SettingRepository settingRepository, UserAgentParser userAgentParser) {
    super(userAgentParser, settingRepository);
    this.userAgentParser = userAgentParser;
  }

  private final UserAgentParser userAgentParser;
}
