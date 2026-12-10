package cn.tolim.brainid.mgt.configuration;

import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.DEFAULT_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.communal.constant.SessionConstants.CURRENT_STATUS;
import static cn.tolim.brainid.communal.constant.SynchronizerConstants.EVENT_RECEIVE_PATH;
import static cn.tolim.brainid.core.security.PublicSecretEndpoint.PUBLIC_SECRET_PATH;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_BASIC_DEFAULT_SETTINGS;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_BASIC_REMEMBER_ME_VALID_TIME;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_DEFENSE_POLICY_KEY;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_SESSION_MAXIMUM;
import static cn.tolim.brainid.support.constant.BrainIdConstants.API_PATH;
import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_CSRF_COOKIE_NAME;
import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_CSRF_HEADER_NAME;
import static cn.tolim.brainid.support.security.constant.SecurityConstants.FORM_LOGIN;
import static cn.tolim.brainid.support.security.constant.SecurityConstants.LOGOUT_PATH;
import static org.springframework.security.config.Customizer.withDefaults;
import static org.springframework.security.web.header.writers.XXssProtectionHeaderWriter.HeaderValue.ENABLED_MODE_BLOCK;
import static org.springframework.web.cors.CorsConfiguration.ALL;

import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.authentication.core.jackjson.AuthenticationJacksonModule;
import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.mgt.authentication.AuthenticationTrustResolverImpl;
import cn.tolim.brainid.mgt.authentication.MgtAccessDeniedHandler;
import cn.tolim.brainid.mgt.authentication.MgtAuthenticationEntryPoint;
import cn.tolim.brainid.mgt.authentication.MgtAuthenticationFailureEventListener;
import cn.tolim.brainid.mgt.authentication.MgtAuthenticationFailureHandler;
import cn.tolim.brainid.mgt.authentication.MgtAuthenticationSuccessHandler;
import cn.tolim.brainid.mgt.authentication.MgtLogoutSuccessEventListener;
import cn.tolim.brainid.mgt.authentication.MgtLogoutSuccessHandler;
import cn.tolim.brainid.mgt.authentication.MgtSessionInformationExpiredStrategy;
import cn.tolim.brainid.support.geo.GeoLocationParser;
import cn.tolim.brainid.support.security.authentication.LoginPasswordDecryptingFilter;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetailsSource;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.BeanClassLoaderAware;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.annotation.web.configurers.CorsConfigurer;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.config.annotation.web.configurers.ExceptionHandlingConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.annotation.web.configurers.LogoutConfigurer;
import org.springframework.security.config.annotation.web.configurers.RememberMeConfigurer;
import org.springframework.security.config.annotation.web.configurers.SecurityContextConfigurer;
import org.springframework.security.config.annotation.web.configurers.SessionManagementConfigurer;
import org.springframework.security.jackson.SecurityJacksonModules;
import static cn.tolim.brainid.authentication.mail.configurer.MailOtpAuthenticationConfigurer.mailOtp;
import static cn.tolim.brainid.authentication.sms.configurer.SmsOtpAuthenticationConfigurer.smsOtp;
import static cn.tolim.brainid.communal.constant.UserConstants.FORGET_PASSWORD;
import static cn.tolim.brainid.communal.constant.UserConstants.FORGET_PASSWORD_CODE;
import static cn.tolim.brainid.communal.constant.UserConstants.PREPARE_FORGET_PASSWORD;
import static cn.tolim.brainid.support.constant.BrainIdConstants.V1_API_PATH;
import cn.tolim.brainid.authentication.mail.configurer.MailOtpAuthenticationConfigurer;
import cn.tolim.brainid.authentication.sms.configurer.SmsOtpAuthenticationConfigurer;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.access.ExceptionTranslationFilter;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.session.security.web.authentication.SpringSessionRememberMeServices;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

@EnableMethodSecurity
@Configuration(proxyBeanMethods = false)
public class MgtSecurityConfiguration implements BeanClassLoaderAware {

  @Bean
  public WebSecurityCustomizer webSecurityCustomizer() {
    return web -> {};
  }

  @RefreshScope
  @Bean(name = DEFAULT_SECURITY_FILTER_CHAIN)
  public SecurityFilterChain securityFilterChain(
      HttpSecurity httpSecurity, UserDetailsService userDetailsService, OtpContextHelp otpContextHelp)
      throws Exception {
    AuthenticationSuccessHandler successHandler = authenticationSuccessHandler();
    AuthenticationFailureHandler failureHandler = new MgtAuthenticationFailureHandler();
    WebAuthenticationDetailsSource detailsSource =
        authenticationDetailsSource(geoLocationParser, userAgentParser);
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
        .sessionManagement(withSessionManagementConfigurerDefaults())
        .formLogin(form ->
            form.loginProcessingUrl(FORM_LOGIN)
                .successHandler(successHandler)
                .failureHandler(failureHandler)
                .authenticationDetailsSource(detailsSource))
        .addFilterBefore(
            new LoginPasswordDecryptingFilter(), UsernamePasswordAuthenticationFilter.class);

    MailOtpAuthenticationConfigurer mailOtpAuthenticationConfigurer =
        mailOtp(userRepository, userDetailsService, otpContextHelp)
            .successHandler(successHandler)
            .failureHandler(failureHandler)
            .authenticationDetailsSource(detailsSource);
    httpSecurity.with(mailOtpAuthenticationConfigurer, configurer -> {});
    SmsOtpAuthenticationConfigurer smsOtpAuthenticationConfigurer =
        smsOtp(userRepository, userDetailsService, otpContextHelp)
            .successHandler(successHandler)
            .failureHandler(failureHandler)
            .authenticationDetailsSource(detailsSource);
    httpSecurity.with(smsOtpAuthenticationConfigurer, configurer -> {});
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
      registry
          .requestMatchers(PathPatternRequestMatcher.pathPattern(HttpMethod.POST, FORM_LOGIN))
          .permitAll();
      String userProfilePath = V1_API_PATH + "/user/profile";
      registry
          .requestMatchers(
              PathPatternRequestMatcher.pathPattern(
                  HttpMethod.GET, userProfilePath + FORGET_PASSWORD_CODE))
          .permitAll();
      registry
          .requestMatchers(
              PathPatternRequestMatcher.pathPattern(
                  HttpMethod.POST, userProfilePath + PREPARE_FORGET_PASSWORD))
          .permitAll();
      registry
          .requestMatchers(
              PathPatternRequestMatcher.pathPattern(
                  HttpMethod.PUT, userProfilePath + FORGET_PASSWORD))
          .permitAll();
      registry.anyRequest().authenticated();
    };
  }

  public Customizer<SecurityContextConfigurer<HttpSecurity>> securityContext() {
    return configurer -> {};
  }

  public Customizer<SessionManagementConfigurer<HttpSecurity>>
      withSessionManagementConfigurerDefaults() {
    SettingEntity setting = settingRepository.findByName(SECURITY_SESSION_MAXIMUM);
    String defaultSessionMaximum = SECURITY_BASIC_DEFAULT_SETTINGS.get(SECURITY_SESSION_MAXIMUM);
    String sessionMaximum =
        Objects.isNull(setting)
            ? defaultSessionMaximum
            : "0".equals(setting.getValue()) ? defaultSessionMaximum : setting.getValue();
    return configurer -> {
      configurer.sessionFixation().changeSessionId();
      configurer
          .maximumSessions(Integer.parseInt(sessionMaximum))
          .expiredSessionStrategy(new MgtSessionInformationExpiredStrategy());
    };
  }

  public Customizer<LogoutConfigurer<HttpSecurity>> withLogoutConfigurerDefaults() {
    return configurer ->
        configurer
            .logoutUrl(LOGOUT_PATH)
            .logoutSuccessHandler(new MgtLogoutSuccessHandler())
            .permitAll();
  }

  public Customizer<HeadersConfigurer<HttpSecurity>> withHeadersConfigurerDefaults() {
    List<SettingEntity> list = settingRepository.findByNameIn(SECURITY_DEFENSE_POLICY_KEY);
    Map<String, String> map =
        list.stream()
            .collect(
                Collectors.toMap(
                    SettingEntity::getName, SettingEntity::getValue, (key1, key2) -> key2));
    String contentSecurityPolicy =
        map.containsKey(SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY)
            ? map.get(SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY)
                .replace("\n", "")
                .replace("\r\n", "")
            : SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS.get(
                SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY);
    return configurer ->
        configurer
            .xssProtection(xssProtection -> xssProtection.headerValue(ENABLED_MODE_BLOCK))
            .contentSecurityPolicy(config -> config.policyDirectives(contentSecurityPolicy))
            .referrerPolicy(referrerPolicyConfig ->
                referrerPolicyConfig.policy(
                    ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
            .frameOptions(HeadersConfigurer.FrameOptionsConfig::deny)
            .contentTypeOptions(contentTypeOptionsConfig -> {})
            .permissionsPolicyHeader(permissionsPolicyConfig ->
                permissionsPolicyConfig.policy(
                    "camera=(), fullscreen=(self), geolocation=(), gyroscope=(), magnetometer=(),"
                        + " microphone=(), midi=(), payment=(), sync-xhr=()"));
  }

  public Customizer<CorsConfigurer<HttpSecurity>> withCorsConfigurerDefaults() {
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOriginPatterns(List.of(ALL));
    configuration.applyPermitDefaultValues();
    configuration.setAllowCredentials(true);
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", configuration);
    return configurer -> configurer.configurationSource(source);
  }

  public Customizer<ExceptionHandlingConfigurer<HttpSecurity>> withExceptionConfigurerDefaults() {
    return configurer -> {
      configurer.authenticationEntryPoint(new MgtAuthenticationEntryPoint(userAgentParser));
      configurer.accessDeniedHandler(new MgtAccessDeniedHandler());
      configurer.withObjectPostProcessor(
          new ObjectPostProcessor<ExceptionTranslationFilter>() {
            @Override
            public <O extends ExceptionTranslationFilter> O postProcess(O filter) {
              filter.setAuthenticationTrustResolver(new AuthenticationTrustResolverImpl());
              return filter;
            }
          });
    };
  }

  public Customizer<RememberMeConfigurer<HttpSecurity>> withRememberMeConfigurerDefaults() {
    SpringSessionRememberMeServices rememberMeServices = new SpringSessionRememberMeServices();
    rememberMeServices.setAlwaysRemember(false);
    SettingEntity setting = settingRepository.findByName(SECURITY_BASIC_REMEMBER_ME_VALID_TIME);
    String rememberMeValiditySeconds =
        Objects.isNull(setting)
            ? SECURITY_BASIC_DEFAULT_SETTINGS.get(SECURITY_BASIC_REMEMBER_ME_VALID_TIME)
            : setting.getValue();
    rememberMeServices.setValiditySeconds(Integer.parseInt(rememberMeValiditySeconds));
    return configurer -> configurer.rememberMeServices(rememberMeServices);
  }

  public Customizer<CsrfConfigurer<HttpSecurity>> withCsrfConfigurerDefaults(
      RequestMatcher... ignoringRequestMatchers) {
    return csrf -> {
      CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
      repository.setCookieName(DEFAULT_CSRF_COOKIE_NAME);
      repository.setHeaderName(DEFAULT_CSRF_HEADER_NAME);
      csrf.csrfTokenRequestHandler(
          new cn.tolim.brainid.support.security.csrf.SpaCsrfTokenRequestHandler());
      csrf.ignoringRequestMatchers(ignoringRequestMatchers).csrfTokenRepository(repository);
    };
  }

  private AuthenticationSuccessHandler authenticationSuccessHandler() {
    return new MgtAuthenticationSuccessHandler(userRepository, auditEventPublish);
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
      GeoLocationParser geoLocationParser, UserAgentParser userAgentParser) {
    return new WebAuthenticationDetailsSource(geoLocationParser, userAgentParser);
  }

  private ClassLoader loader;

  @Override
  public void setBeanClassLoader(@NonNull ClassLoader classLoader) {
    this.loader = classLoader;
  }

  private final UserRepository userRepository;

  private final SettingRepository settingRepository;

  private final AuditEventPublish auditEventPublish;

  private final UserAgentParser userAgentParser;

  private final GeoLocationParser geoLocationParser;

  public MgtSecurityConfiguration(
      UserRepository userRepository,
      SettingRepository settingRepository,
      AuditEventPublish auditEventPublish,
      UserAgentParser userAgentParser,
      GeoLocationParser geoLocationParser) {
    this.userRepository = userRepository;
    this.settingRepository = settingRepository;
    this.auditEventPublish = auditEventPublish;
    this.userAgentParser = userAgentParser;
    this.geoLocationParser = geoLocationParser;
  }
}
