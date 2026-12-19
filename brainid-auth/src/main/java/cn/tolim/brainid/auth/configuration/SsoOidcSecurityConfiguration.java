package cn.tolim.brainid.auth.configuration;

import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.OIDC_PROTOCOL_SECURITY_FILTER_CHAIN;
import static org.springframework.security.config.http.SessionCreationPolicy.NEVER;

import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.auth.authentication.AuthenticationRateLimitFilter;
import cn.tolim.brainid.auth.authentication.PasswordResetRequiredFilter;
import cn.tolim.brainid.auth.configuration.security.AbstractSecurityConfiguration;
import cn.tolim.brainid.auth.configuration.security.BuiltInRegisteredClientRepository;
import cn.tolim.brainid.support.security.redis.PrefixedStringRedisSerializer;
import cn.tolim.brainid.communal.repository.app.AppOidcConfigRepository;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.protocol.oidc.OidcOpenApiCustomizer;
import cn.tolim.brainid.protocol.oidc.authentication.AccessTokenAuthenticationManagerResolver;
import cn.tolim.brainid.protocol.oidc.authentication.OAuth2AuthenticationFailureEventListener;
import cn.tolim.brainid.protocol.oidc.authentication.OAuth2AuthenticationSuccessEventListener;
import cn.tolim.brainid.protocol.oidc.authentication.RedisOAuth2AuthorizationConsentService;
import cn.tolim.brainid.protocol.oidc.authentication.RedisOAuth2AuthorizationServiceWrapper;
import cn.tolim.brainid.protocol.oidc.authorization.client.OidcConfigRegisteredClientRepository;
import cn.tolim.brainid.protocol.oidc.authorization.token.OAuth2TokenCustomizer;
import cn.tolim.brainid.protocol.oidc.configurers.ClientJwkSource;
import cn.tolim.brainid.protocol.oidc.configurers.OAuth2AuthorizationServerConfigurer;
import cn.tolim.brainid.protocol.oidc.jackson.OidcProtocolJacksonModule;
import cn.tolim.brainid.protocol.oidc.token.OpaqueTokenIntrospector;
import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.security.web.ClientIpResolver;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.cache.autoconfigure.CacheProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.jackson.SecurityJacksonModules;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationConsent;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationConsentService;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationProvider;
import org.springframework.security.oauth2.server.resource.authentication.OpaqueTokenAuthenticationProvider;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

@AutoConfigureBefore(SsoSecurityConfiguration.class)
@Configuration(proxyBeanMethods = false)
public class SsoOidcSecurityConfiguration extends AbstractSecurityConfiguration {

  @Bean(value = OIDC_PROTOCOL_SECURITY_FILTER_CHAIN)
  @RefreshScope
  public SecurityFilterChain oidcProtocolSecurityFilterChain(
      HttpSecurity httpSecurity,
      AccessTokenAuthenticationManagerResolver authenticationManagerResolver,
      StringRedisTemplate redisTemplate,
      CacheProperties cacheProperties,
      SupportProperties supportProperties,
      ClientIpResolver clientIpResolver)
      throws Exception {
    httpSecurity
        .getSharedObject(AuthenticationManagerBuilder.class)
        .parentAuthenticationManager(null);
    OAuth2AuthorizationServerConfigurer serverConfigurer =
        new OAuth2AuthorizationServerConfigurer(userAgentParser);
    RequestMatcher endpointsMatcher = serverConfigurer.getEndpointsMatcher();
    OrRequestMatcher requestMatcher = new OrRequestMatcher(endpointsMatcher);
    httpSecurity
        .securityMatcher(endpointsMatcher)
        .authorizeHttpRequests(authorize -> authorize.anyRequest().authenticated())
        .securityContext(securityContext())
        .addFilterAfter(new PasswordResetRequiredFilter(), SecurityContextHolderFilter.class)
        .addFilterAfter(
            new AuthenticationRateLimitFilter(
                redisTemplate, cacheProperties, supportProperties, clientIpResolver),
            PasswordResetRequiredFilter.class)
        .csrf(withCsrfConfigurerDefaults(requestMatcher))
        .headers(withHeadersConfigurerDefaults())
        .cors(withCorsConfigurerDefaults())
        .sessionManagement(configurer -> configurer.sessionCreationPolicy(NEVER))
        .with(serverConfigurer, configurer -> {})
        .oauth2ResourceServer(
            configurer -> configurer.authenticationManagerResolver(authenticationManagerResolver));
    return httpSecurity.build();
  }

  @Bean
  public org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer<
          JwtEncodingContext>
      tokenCustomizer() {
    return new OAuth2TokenCustomizer();
  }

  @Bean
  public AccessTokenAuthenticationManagerResolver authenticationManagerResolver(
      JwtDecoder jwtDecoder, OAuth2AuthorizationService authorizationService) {
    return new AccessTokenAuthenticationManagerResolver(
        new JwtAuthenticationProvider(jwtDecoder),
        new OpaqueTokenAuthenticationProvider(new OpaqueTokenIntrospector(authorizationService)));
  }

  @Bean
  public OAuth2AuthorizationService authorizationService(
      RedisConnectionFactory redisConnectionFactory,
      CacheProperties cacheProperties,
      RegisteredClientRepository clientRepository) {
    RedisTemplate<String, String> redisTemplate =
        getStringRedisTemplate(redisConnectionFactory, cacheProperties);
    return new RedisOAuth2AuthorizationServiceWrapper(redisTemplate, clientRepository);
  }

  @Bean
  public JwtDecoder jwtDecoder(JWKSource<SecurityContext> jwkSource) {
    return OAuth2AuthorizationServerConfigurer.jwtDecoder(jwkSource);
  }

  @Bean
  JWKSource<SecurityContext> jwkSource() {
    return new ClientJwkSource();
  }

  @Bean
  public RegisteredClientRepository registeredClientRepository(
      AppOidcConfigRepository appOidcConfigRepository,
      InternalClientRegistrations internalClientRegistrations) {
    return new BuiltInRegisteredClientRepository(
        internalClientRegistrations.getClients(),
        new OidcConfigRegisteredClientRepository(appOidcConfigRepository));
  }

  @Bean
  public OAuth2AuthorizationConsentService authorizationConsentService(
      RedisConnectionFactory redisConnectionFactory, CacheProperties cacheProperties) {
    RedisTemplate<String, Object> redisTemplate = new RedisTemplate<>();
    redisTemplate.setConnectionFactory(redisConnectionFactory);
    redisTemplate.setKeySerializer(
        new PrefixedStringRedisSerializer(cacheProperties.getRedis().getKeyPrefix()));
    redisTemplate.setValueSerializer(consentValueSerializer());
    redisTemplate.afterPropertiesSet();
    return new RedisOAuth2AuthorizationConsentService(redisTemplate);
  }

  private RedisSerializer<Object> consentValueSerializer() {
    BasicPolymorphicTypeValidator.Builder validator =
        BasicPolymorphicTypeValidator.builder()
            .allowIfSubType(OAuth2AuthorizationConsent.class)
            .allowIfSubType((context, type) -> type.getName().startsWith("java.util."))
            .allowIfSubType((context, type) -> type.getName().startsWith("java.lang."))
            .allowIfSubType((context, type) -> type.getName().startsWith("java.time."));
    List<JacksonModule> modules =
        new ArrayList<>(SecurityJacksonModules.getModules(getClass().getClassLoader(), validator));
    modules.addAll(OidcProtocolJacksonModule.getModules());
    JsonMapper mapper = JsonMapper.builder().addModules(modules).build();
    return new GenericJacksonJsonRedisSerializer(mapper);
  }

  @Bean
  public ApplicationListener<AuthenticationSuccessEvent>
      oauth2ProtocolAuthenticationSuccessEventListener(
          AuditEventPublish auditEventPublish, OAuth2AuthorizationService authorizationService) {
    return new OAuth2AuthenticationSuccessEventListener(auditEventPublish, authorizationService);
  }

  @Bean
  public ApplicationListener<AbstractAuthenticationFailureEvent>
      oauth2AuthenticationFailureEventListener(AuditEventPublish auditEventPublish) {
    return new OAuth2AuthenticationFailureEventListener(auditEventPublish);
  }

  @Bean
  public OidcOpenApiCustomizer oidcOpenApiCustomizer() {
    return new OidcOpenApiCustomizer();
  }

  public SsoOidcSecurityConfiguration(
      SettingRepository settingRepository, UserAgentParser userAgentParser) {
    super(userAgentParser, settingRepository);
    this.userAgentParser = userAgentParser;
  }

  private final UserAgentParser userAgentParser;
}
