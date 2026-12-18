package cn.tolim.brainid.auth.configuration;

import static org.springframework.security.config.http.SessionCreationPolicy.NEVER;

import cn.tolim.brainid.auth.authentication.PasswordResetRequiredFilter;
import cn.tolim.brainid.auth.configuration.security.AbstractSecurityConfiguration;
import cn.tolim.brainid.auth.configuration.security.BuiltInOnlyRegisteredClientRepository;
import cn.tolim.brainid.auth.oidc.BackChannelLogoutSender;
import cn.tolim.brainid.auth.oidc.InternalJwkSource;
import cn.tolim.brainid.auth.oidc.InternalOidcProvider;
import cn.tolim.brainid.auth.oidc.SessionAuthorizationIndex;
import cn.tolim.brainid.auth.oidc.SessionIndexedAuthorizationService;
import cn.tolim.brainid.auth.oidc.SessionLogoutListener;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.protocol.oidc.constant.OidcProtocolConstants;
import cn.tolim.brainid.rabbitmq.publisher.BrainIdRabbitMqPublisher;
import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.HttpUrlUtils;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.cache.autoconfigure.CacheProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.oauth2.server.authorization.OAuth2AuthorizationServerConfigurer;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.util.matcher.RequestMatcher;

@AutoConfigureBefore(SsoSecurityConfiguration.class)
@Configuration(proxyBeanMethods = false)
public class SsoInternalOidcSecurityConfiguration extends AbstractSecurityConfiguration {

  @Bean
  public InternalOidcProvider internalOidcProvider(
      InternalClientRegistrations internalClientRegistrations,
      SupportProperties supportProperties,
      RedisConnectionFactory redisConnectionFactory,
      CacheProperties cacheProperties) {
    String issuer = HttpUrlUtils.format(supportProperties.getServer().getAuthPublicBaseUrl());
    if (StringUtils.isBlank(issuer)) {
      throw new IllegalStateException(Messages.get("error.auth.oidc.issuer_missing"));
    }
    RedisTemplate<String, String> redisTemplate =
        getStringRedisTemplate(redisConnectionFactory, cacheProperties);
    SessionAuthorizationIndex sessionIndex = new SessionAuthorizationIndex(redisTemplate);
    BuiltInOnlyRegisteredClientRepository clientRepository =
        new BuiltInOnlyRegisteredClientRepository(internalClientRegistrations.getClients());
    SessionIndexedAuthorizationService authorizationService =
        new SessionIndexedAuthorizationService(redisTemplate, clientRepository, sessionIndex);
    authorizationService.setPrefix(OidcProtocolConstants.OIDC_PROTOCOL_CACHE_PREFIX + "internal:");
    AuthorizationServerSettings settings =
        AuthorizationServerSettings.builder().issuer(issuer).build();
    return new InternalOidcProvider(
        settings,
        clientRepository,
        authorizationService,
        new InternalJwkSource(redisTemplate),
        sessionIndex);
  }

  @Bean
  public BackChannelLogoutSender backChannelLogoutSender(InternalOidcProvider provider) {
    return new BackChannelLogoutSender(provider);
  }

  @Bean
  public SessionLogoutListener sessionLogoutListener(
      BackChannelLogoutSender sender, BrainIdRabbitMqPublisher publisher) {
    return new SessionLogoutListener(sender, publisher);
  }

  @Bean(name = "internalOidcSecurityFilterChain")
  @RefreshScope
  public SecurityFilterChain internalOidcSecurityFilterChain(
      HttpSecurity httpSecurity, InternalOidcProvider provider) throws Exception {
    httpSecurity.setSharedObject(RegisteredClientRepository.class, provider.clientRepository());
    httpSecurity.setSharedObject(OAuth2AuthorizationService.class, provider.authorizationService());
    httpSecurity.setSharedObject(JWKSource.class, provider.jwkSource());
    httpSecurity.setSharedObject(AuthorizationServerSettings.class, provider.settings());
    NimbusJwtDecoder jwtDecoder =
        NimbusJwtDecoder.withJwkSource(provider.jwkSource()).build();
    jwtDecoder.setJwtValidator(
        JwtValidators.createDefaultWithIssuer(provider.settings().getIssuer()));

    OAuth2AuthorizationServerConfigurer serverConfigurer =
        new OAuth2AuthorizationServerConfigurer();
    RequestMatcher endpointsMatcher = serverConfigurer.getEndpointsMatcher();
    httpSecurity
        .securityMatcher(endpointsMatcher)
        .authorizeHttpRequests(authorize -> authorize.anyRequest().authenticated())
        .securityContext(securityContext())
        .addFilterAfter(new PasswordResetRequiredFilter(), SecurityContextHolderFilter.class)
        .exceptionHandling(withExceptionConfigurerDefaults())
        .csrf(withCsrfConfigurerDefaults(endpointsMatcher))
        .headers(withHeadersConfigurerDefaults())
        .cors(withCorsConfigurerDefaults())
        .sessionManagement(configurer -> configurer.sessionCreationPolicy(NEVER))
        .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.decoder(jwtDecoder)))
        .with(serverConfigurer, configurer -> configurer.oidc(oidc -> {}));
    return httpSecurity.build();
  }

  public SsoInternalOidcSecurityConfiguration(
      SettingRepository settingRepository, UserAgentParser userAgentParser) {
    super(userAgentParser, settingRepository);
  }
}
