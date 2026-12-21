package cn.tolim.brainid.portal.configuration;

import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.core.security.configurer.DefaultSecurityConfigurers;
import cn.tolim.brainid.portal.authentication.PortalOidcLoginFailureHandler;
import cn.tolim.brainid.portal.authentication.PortalOidcLoginSuccessHandler;
import cn.tolim.brainid.portal.authentication.PortalSessionInformationExpiredStrategy;
import cn.tolim.brainid.portal.configuration.security.AbstractSecurityConfiguration;
import cn.tolim.brainid.portal.service.UserService;
import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetailsSource;
import cn.tolim.brainid.support.security.oidc.OidcLogoutSuccessHandler;
import cn.tolim.brainid.support.security.oidc.RedisOidcSessionRegistry;
import cn.tolim.brainid.support.util.HttpUrlUtils;
import java.time.Duration;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.session.autoconfigure.DefaultCookieSerializerCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.oauth2.client.OidcBackChannelLogoutHandler;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.oauth2.client.oidc.session.OidcSessionRegistry;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.oidc.IdTokenClaimNames;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class PortalOidcClientConfiguration {

  @Bean
  public OidcLogoutSuccessHandler oidcLogoutSuccessHandler(SupportProperties supportProperties) {
    String portalBaseUrl = supportProperties.getServer().getPortalPublicBaseUrl();
    String postLogoutRedirectUri =
        StringUtils.isBlank(portalBaseUrl)
            ? null
            : StringUtils.removeEnd(portalBaseUrl, "/") + "/";
    return new OidcLogoutSuccessHandler(
        "portal", resolveAuthBaseUrl(supportProperties), postLogoutRedirectUri);
  }

  @Bean
  public ClientRegistrationRepository clientRegistrationRepository(
      SupportProperties supportProperties,
      @Value("${brainid.auth.client-secret:}") String clientSecret) {
    String authBaseUrl = resolveAuthBaseUrl(supportProperties);
    String portalBaseUrl = resolveClientBaseUrl(supportProperties);
    if (StringUtils.isBlank(clientSecret)) {
      throw new IllegalStateException(Messages.get("error.auth.client.secret_missing", "portal"));
    }
    if (StringUtils.isBlank(authBaseUrl)) {
      throw new IllegalStateException(Messages.get("error.auth.oidc.issuer_missing"));
    }
    ClientRegistration registration =
        ClientRegistration.withRegistrationId("portal")
            .clientId("portal")
            .clientName("BrainID Auth")
            .clientSecret(clientSecret)
            .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .redirectUri(portalBaseUrl + "/login/oauth2/code/portal")
            .scope(
                OidcScopes.OPENID, OidcScopes.PROFILE, OidcScopes.EMAIL, OidcScopes.PHONE)
            .authorizationUri(authBaseUrl + "/oauth2/authorize")
            .tokenUri(authBaseUrl + "/oauth2/token")
            .jwkSetUri(authBaseUrl + "/oauth2/jwks")
            .userInfoUri(authBaseUrl + "/userinfo")
            .userNameAttributeName(IdTokenClaimNames.SUB)
            .issuerUri(authBaseUrl)
            .providerConfigurationMetadata(
                Map.of("end_session_endpoint", authBaseUrl + "/connect/logout"))
            .build();
    return new InMemoryClientRegistrationRepository(registration);
  }

  @Bean
  public OidcSessionRegistry oidcSessionRegistry(
      StringRedisTemplate redisTemplate,
      @Value("${spring.cache.redis.key-prefix:brainid}") String keyPrefix) {
    return new RedisOidcSessionRegistry(
        redisTemplate, keyPrefix + ":oidc:client-session:portal", Duration.ofDays(7));
  }

  @Bean
  public OidcBackChannelLogoutHandler oidcBackChannelLogoutHandler(
      OidcSessionRegistry oidcSessionRegistry,
      SupportProperties supportProperties,
      @Value("${server.servlet.session.cookie.name:__Secure-Session-Cookie-44wiygwj}")
          String sessionCookieName) {
    OidcBackChannelLogoutHandler handler = new OidcBackChannelLogoutHandler(oidcSessionRegistry);
    handler.setSessionCookieName(sessionCookieName);
    handler.setLogoutUri(
        StringUtils.removeEnd(resolveClientBaseUrl(supportProperties), "/")
            + "/logout/connect/back-channel/portal");
    return handler;
  }

  // Back-channel logout replays the raw session id as the cookie, so the cookie must stay unencoded.
  @Bean
  public DefaultCookieSerializerCustomizer sessionCookieSerializerCustomizer() {
    return serializer -> serializer.setUseBase64Encoding(false);
  }

  @Bean
  public PortalOidcLoginSuccessHandler oidcLoginSuccessHandler(
      UserService userService,
      UserRepository userRepository,
      AuditEventPublish auditEventPublish,
      WebAuthenticationDetailsSource authenticationDetailsSource,
      OidcSessionRegistry oidcSessionRegistry,
      SupportProperties supportProperties) {
    return new PortalOidcLoginSuccessHandler(
        userService,
        userRepository,
        auditEventPublish,
        authenticationDetailsSource,
        oidcSessionRegistry,
        resolveAuthBaseUrl(supportProperties),
        StringUtils.removeEnd(resolveClientBaseUrl(supportProperties), "/") + "/403");
  }

  @Bean
  public SecurityFilterChain oidcClientSecurityFilterChain(
      HttpSecurity httpSecurity,
      ClientRegistrationRepository clientRegistrationRepository,
      PortalOidcLoginSuccessHandler successHandler,
      SettingRepository settingRepository,
      SessionRegistry sessionRegistry)
      throws Exception {
    DefaultOAuth2AuthorizationRequestResolver resolver =
        new DefaultOAuth2AuthorizationRequestResolver(clientRegistrationRepository);
    resolver.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce());
    int maximumSessions = DefaultSecurityConfigurers.resolveSessionMaximum(settingRepository);
    httpSecurity
        .securityMatcher("/oauth2/**", "/login/oauth2/**", "/logout/connect/back-channel/**")
        .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
        .oidcLogout(oidc -> oidc.backChannel(backChannel -> {}))
        .oauth2Login(
            oauth2 ->
                oauth2
                    .authorizationEndpoint(
                        endpoint -> endpoint.authorizationRequestResolver(resolver))
                    .successHandler(successHandler)
                    .failureHandler(new PortalOidcLoginFailureHandler()))
        .csrf(AbstractSecurityConfiguration.withCsrfConfigurerDefaults())
        .sessionManagement(
            session ->
                session
                    .sessionFixation()
                    .changeSessionId()
                    .maximumSessions(maximumSessions)
                    .sessionRegistry(sessionRegistry)
                    .expiredSessionStrategy(new PortalSessionInformationExpiredStrategy()));
    return httpSecurity.build();
  }

  private static String resolveAuthBaseUrl(SupportProperties supportProperties) {
    return StringUtils.removeEnd(
        HttpUrlUtils.format(supportProperties.getServer().getAuthPublicBaseUrl()), "/");
  }

  private static String resolveClientBaseUrl(SupportProperties supportProperties) {
    String baseUrl =
        StringUtils.removeEnd(supportProperties.getServer().getPortalPublicBaseUrl(), "/");
    if (StringUtils.isBlank(baseUrl)) {
      throw new IllegalStateException(
          Messages.get("error.auth.client.base_url_missing", "portal"));
    }
    return baseUrl;
  }
}
