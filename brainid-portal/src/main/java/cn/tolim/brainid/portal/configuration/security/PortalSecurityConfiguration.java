package cn.tolim.brainid.portal.configuration.security;

import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.DEFAULT_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.CAS_PROTOCOL_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.FORM_PROTOCOL_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.JWT_PROTOCOL_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.SAML_PROTOCOL_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.communal.constant.SessionConstants.CURRENT_STATUS;
import static cn.tolim.brainid.core.security.PublicSecretEndpoint.PUBLIC_SECRET_PATH;
import static cn.tolim.brainid.support.constant.BrainIdConstants.API_PATH;
import static cn.tolim.brainid.support.security.constant.SecurityConstants.LOGOUT_PATH;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.security.config.Customizer.withDefaults;

import cn.tolim.brainid.authentication.core.jackjson.AuthenticationJacksonModule;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.core.security.filter.ContentSecurityPolicyFilter;
import cn.tolim.brainid.portal.authentication.PortalLogoutSuccessEventListener;
import cn.tolim.brainid.support.geo.GeoLocationParser;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetailsSource;
import cn.tolim.brainid.support.security.oidc.OidcLogoutContextHandler;
import cn.tolim.brainid.support.security.oidc.OidcLogoutSuccessHandler;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.BeanClassLoaderAware;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.annotation.web.configurers.LogoutConfigurer;
import org.springframework.security.config.annotation.web.configurers.RequestCacheConfigurer;
import org.springframework.security.jackson.SecurityJacksonModules;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

@EnableMethodSecurity
@Configuration(proxyBeanMethods = false)
public class PortalSecurityConfiguration extends AbstractSecurityConfiguration
    implements BeanClassLoaderAware {

  @Bean
  public WebSecurityCustomizer webSecurityCustomizer() {
    return web ->
        web.ignoring()
            .requestMatchers(
                PathPatternRequestMatcher.pathPattern(GET, "/css/**"),
                PathPatternRequestMatcher.pathPattern(GET, "/js/**"),
                PathPatternRequestMatcher.pathPattern(GET, "/webjars/**"),
                PathPatternRequestMatcher.pathPattern(GET, "/images/**"),
                PathPatternRequestMatcher.pathPattern(GET, "/favicon.ico"));
  }

  @Bean
  public ContentSecurityPolicyFilter contentSecurityPolicyFilter(SettingRepository settingRepository) {
    return new ContentSecurityPolicyFilter(settingRepository);
  }

  @RefreshScope
  @Bean(name = DEFAULT_SECURITY_FILTER_CHAIN)
  @DependsOn({FORM_PROTOCOL_SECURITY_FILTER_CHAIN, JWT_PROTOCOL_SECURITY_FILTER_CHAIN, CAS_PROTOCOL_SECURITY_FILTER_CHAIN, SAML_PROTOCOL_SECURITY_FILTER_CHAIN})
  public SecurityFilterChain securityFilterChain(HttpSecurity httpSecurity) throws Exception {
    httpSecurity
        .securityMatcher(API_PATH + "/**")
        .authorizeHttpRequests(withHttpAuthorizeRequests())
        .securityContext(securityContext())
        .requestCache(withRequestCacheConfigurer())
        .x509(withDefaults())
        .exceptionHandling(withExceptionConfigurerDefaults())
        .rememberMe(withRememberMeConfigurerDefaults())
        .csrf(withCsrfConfigurerDefaults())
        .headers(withHeadersConfigurerDefaults())
        .cors(withCorsConfigurerDefaults())
        .logout(withLogoutConfigurerDefaults())
        .sessionManagement(withSessionManagementConfigurerDefaults());
    return httpSecurity.build();
  }

  public Customizer<LogoutConfigurer<HttpSecurity>> withLogoutConfigurerDefaults() {
    return configurer ->
        configurer
            .logoutUrl(LOGOUT_PATH)
            .addLogoutHandler(new OidcLogoutContextHandler())
            .logoutSuccessHandler(oidcLogoutSuccessHandler)
            .permitAll();
  }

  public Customizer<
          AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry>
      withHttpAuthorizeRequests() {
    return registry -> {
      registry
          .requestMatchers(PathPatternRequestMatcher.pathPattern(GET, PUBLIC_SECRET_PATH))
          .permitAll();
      registry
          .requestMatchers(PathPatternRequestMatcher.pathPattern(GET, CURRENT_STATUS))
          .permitAll();
      registry.anyRequest().authenticated();
    };
  }

  @Bean
  @ConditionalOnMissingBean
  public PortalLogoutSuccessEventListener logoutSuccessEventListener() {
    return new PortalLogoutSuccessEventListener();
  }

  public static Customizer<RequestCacheConfigurer<HttpSecurity>> withRequestCacheConfigurer() {
    return configurer -> {};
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
            .addModules(new PortalSessionJacksonModule())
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

  private final OidcLogoutSuccessHandler oidcLogoutSuccessHandler;

  public PortalSecurityConfiguration(
      UserAgentParser userAgentParser,
      SettingRepository settingRepository,
      OidcLogoutSuccessHandler oidcLogoutSuccessHandler) {
    super(userAgentParser, settingRepository);
    this.oidcLogoutSuccessHandler = oidcLogoutSuccessHandler;
  }
}
