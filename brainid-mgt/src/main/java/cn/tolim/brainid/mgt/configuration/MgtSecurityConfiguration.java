package cn.tolim.brainid.mgt.configuration;

import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.DEFAULT_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.communal.constant.SessionConstants.CURRENT_STATUS;
import static cn.tolim.brainid.communal.constant.SynchronizerConstants.EVENT_RECEIVE_PATH;
import static cn.tolim.brainid.core.security.PublicSecretEndpoint.PUBLIC_SECRET_PATH;
import static cn.tolim.brainid.support.constant.BrainIdConstants.API_PATH;
import static cn.tolim.brainid.support.security.constant.SecurityConstants.LOGOUT_PATH;
import static org.springframework.security.config.Customizer.withDefaults;

import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.authentication.core.jackjson.AuthenticationJacksonModule;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.core.security.configurer.DefaultSecurityConfigurers;
import cn.tolim.brainid.core.security.filter.ContentSecurityPolicyFilter;
import cn.tolim.brainid.mgt.authentication.AuthenticationTrustResolverImpl;
import cn.tolim.brainid.mgt.authentication.MgtAccessDeniedHandler;
import cn.tolim.brainid.mgt.authentication.MgtAuthenticationEntryPoint;
import cn.tolim.brainid.mgt.authentication.MgtAuthenticationFailureEventListener;
import cn.tolim.brainid.mgt.authentication.MgtLogoutSuccessEventListener;
import cn.tolim.brainid.mgt.authentication.MgtSessionInformationExpiredStrategy;
import cn.tolim.brainid.support.geo.GeoLocationParser;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetailsSource;
import cn.tolim.brainid.support.security.oidc.OidcLogoutContextHandler;
import cn.tolim.brainid.support.security.oidc.OidcLogoutSuccessHandler;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import org.springframework.beans.factory.BeanClassLoaderAware;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.http.HttpMethod;
import org.jspecify.annotations.NonNull;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.annotation.web.configurers.ExceptionHandlingConfigurer;
import org.springframework.security.config.annotation.web.configurers.LogoutConfigurer;
import org.springframework.security.config.annotation.web.configurers.SessionManagementConfigurer;
import org.springframework.security.jackson.SecurityJacksonModules;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

@EnableMethodSecurity
@Configuration(proxyBeanMethods = false)
public class MgtSecurityConfiguration extends DefaultSecurityConfigurers
    implements BeanClassLoaderAware {

  @Bean
  public WebSecurityCustomizer webSecurityCustomizer() {
    return web -> {};
  }

  @Bean
  public ContentSecurityPolicyFilter contentSecurityPolicyFilter(SettingRepository settingRepository) {
    return new ContentSecurityPolicyFilter(settingRepository);
  }

  @RefreshScope
  @Bean(name = DEFAULT_SECURITY_FILTER_CHAIN)
  public SecurityFilterChain securityFilterChain(HttpSecurity httpSecurity) throws Exception {
    httpSecurity
        .securityMatcher(API_PATH + "/**")
        .authorizeHttpRequests(authorizeHttpRequests())
        .securityContext(securityContext())
        .x509(withDefaults())
        .exceptionHandling(withExceptionConfigurerDefaults())
        .rememberMe(withRememberMeConfigurerDefaults())
        .csrf(
            withCsrfConfigurerDefaults(
                PathPatternRequestMatcher.pathPattern(EVENT_RECEIVE_PATH + "/{code}")))
        .headers(withHeadersConfigurerDefaults())
        .cors(withCorsConfigurerDefaults())
        .logout(withLogoutConfigurerDefaults())
        .sessionManagement(withSessionManagementConfigurerDefaults());
    return httpSecurity.build();
  }

  public Customizer<
          AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry>
      authorizeHttpRequests() {
    return registry -> {
      registry
          .requestMatchers(PathPatternRequestMatcher.pathPattern(EVENT_RECEIVE_PATH + "/{code}"))
          .permitAll();
      registry
          .requestMatchers(PathPatternRequestMatcher.pathPattern(HttpMethod.GET, CURRENT_STATUS))
          .permitAll();
      registry
          .requestMatchers(
              PathPatternRequestMatcher.pathPattern(HttpMethod.GET, PUBLIC_SECRET_PATH))
          .permitAll();
      registry.anyRequest().authenticated();
    };
  }

  public Customizer<SessionManagementConfigurer<HttpSecurity>>
      withSessionManagementConfigurerDefaults() {
    return withSessionManagementConfigurerDefaults(new MgtSessionInformationExpiredStrategy());
  }

  public Customizer<LogoutConfigurer<HttpSecurity>> withLogoutConfigurerDefaults() {
    return configurer ->
        configurer
            .logoutUrl(LOGOUT_PATH)
            .addLogoutHandler(new OidcLogoutContextHandler())
            .logoutSuccessHandler(oidcLogoutSuccessHandler)
            .permitAll();
  }

  public Customizer<ExceptionHandlingConfigurer<HttpSecurity>> withExceptionConfigurerDefaults() {
    return withExceptionConfigurerDefaults(
        new MgtAuthenticationEntryPoint(userAgentParser),
        new MgtAccessDeniedHandler(),
        new AuthenticationTrustResolverImpl());
  }

  @Bean
  @ConditionalOnMissingBean
  public MgtAuthenticationFailureEventListener authenticationFailureEventListener() {
    return new MgtAuthenticationFailureEventListener();
  }

  @Bean
  @ConditionalOnMissingBean
  public MgtLogoutSuccessEventListener logoutSuccessEventListener() {
    return new MgtLogoutSuccessEventListener();
  }

  @Bean
  @ConditionalOnMissingBean
  public RedisSerializer<Object> springSessionDefaultRedisSerializer() {
    return sessionRedisSerializer(this.loader);
  }

  static RedisSerializer<Object> sessionRedisSerializer(ClassLoader classLoader) {
    BasicPolymorphicTypeValidator.Builder validator =
        BasicPolymorphicTypeValidator.builder()
            .allowIfSubType((context, type) -> type.getName().startsWith("cn.tolim.brainid."))
            .allowIfSubType((context, type) -> type.getName().startsWith("java.util."))
            .allowIfSubType((context, type) -> type.getName().startsWith("java.lang."))
            .allowIfSubType((context, type) -> type.getName().startsWith("java.time."));
    JsonMapper mapper =
        JsonMapper.builder()
            .addModules(SecurityJacksonModules.getModules(classLoader, validator))
            .addModules(new AuthenticationJacksonModule())
            .addModules(new MgtSessionJacksonModule())
            .build();
    return new GenericJacksonJsonRedisSerializer(mapper);
  }

  @Bean
  public WebAuthenticationDetailsSource authenticationDetailsSource(
      GeoLocationParser geoLocationParser,
      UserAgentParser userAgentParser,
      cn.tolim.brainid.support.security.web.ClientIpResolver clientIpResolver) {
    return new WebAuthenticationDetailsSource(geoLocationParser, userAgentParser, clientIpResolver);
  }

  private ClassLoader loader;

  @Override
  public void setBeanClassLoader(@NonNull ClassLoader classLoader) {
    this.loader = classLoader;
  }

  private final UserRepository userRepository;

  private final AuditEventPublish auditEventPublish;

  private final UserAgentParser userAgentParser;

  private final GeoLocationParser geoLocationParser;

  private final OidcLogoutSuccessHandler oidcLogoutSuccessHandler;

  public MgtSecurityConfiguration(
      UserRepository userRepository,
      SettingRepository settingRepository,
      AuditEventPublish auditEventPublish,
      UserAgentParser userAgentParser,
      GeoLocationParser geoLocationParser,
      OidcLogoutSuccessHandler oidcLogoutSuccessHandler) {
    super(settingRepository);
    this.userRepository = userRepository;
    this.auditEventPublish = auditEventPublish;
    this.userAgentParser = userAgentParser;
    this.geoLocationParser = geoLocationParser;
    this.oidcLogoutSuccessHandler = oidcLogoutSuccessHandler;
  }
}
