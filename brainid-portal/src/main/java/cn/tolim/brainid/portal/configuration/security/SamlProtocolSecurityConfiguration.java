package cn.tolim.brainid.portal.configuration.security;

import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.SAML_PROTOCOL_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.SamlEndpointConstants.SAML_METADATA_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.SamlEndpointConstants.SAML_SLO_PATH;
import static org.springframework.security.config.http.SessionCreationPolicy.NEVER;

import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.protocol.saml.RedisSamlReplayCache;
import cn.tolim.brainid.protocol.saml.SamlOpenApiCustomizer;
import cn.tolim.brainid.protocol.saml.SamlReplayCache;
import cn.tolim.brainid.protocol.saml.configurers.SamlAuthorizationServerConfigurer;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.cache.autoconfigure.CacheProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

@AutoConfigureBefore(PortalSecurityConfiguration.class)
@Configuration(proxyBeanMethods = false)
public class SamlProtocolSecurityConfiguration extends AbstractSecurityConfiguration {

  @Bean(value = SAML_PROTOCOL_SECURITY_FILTER_CHAIN)
  @RefreshScope
  public SecurityFilterChain samlProtocolSecurityFilterChain(HttpSecurity httpSecurity)
      throws Exception {
    httpSecurity.getSharedObject(AuthenticationManagerBuilder.class).parentAuthenticationManager(null);
    SamlAuthorizationServerConfigurer serverConfigurer =
        new SamlAuthorizationServerConfigurer(userAgentParser);
    RequestMatcher endpointsMatcher = serverConfigurer.getEndpointsMatcher();
    httpSecurity
        .securityMatcher(endpointsMatcher)
        .authorizeHttpRequests(
            authorize ->
                authorize
                    .requestMatchers(
                        PathPatternRequestMatcher.pathPattern(HttpMethod.GET, SAML_METADATA_PATH),
                        PathPatternRequestMatcher.pathPattern(HttpMethod.GET, SAML_SLO_PATH),
                        PathPatternRequestMatcher.pathPattern(HttpMethod.POST, SAML_SLO_PATH))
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
  public SamlReplayCache samlReplayCache(
      RedisConnectionFactory redisConnectionFactory, CacheProperties cacheProperties) {
    RedisTemplate<String, String> redisTemplate =
        getStringRedisTemplate(redisConnectionFactory, cacheProperties);
    return new RedisSamlReplayCache(redisTemplate);
  }

  @Bean
  public SamlOpenApiCustomizer samlOpenApiCustomizer() {
    return new SamlOpenApiCustomizer();
  }

  public SamlProtocolSecurityConfiguration(
      SettingRepository settingRepository, UserAgentParser userAgentParser) {
    super(userAgentParser, settingRepository);
    this.userAgentParser = userAgentParser;
  }

  private final UserAgentParser userAgentParser;
}
