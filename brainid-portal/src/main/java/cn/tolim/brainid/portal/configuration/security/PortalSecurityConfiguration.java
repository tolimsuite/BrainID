package cn.tolim.brainid.portal.configuration.security;

import static cn.tolim.brainid.authentication.dingtalk.configurer.DingTalkAuthenticationConfigurer.dingTalkOAuth2;
import static cn.tolim.brainid.authentication.feishu.configurer.FeiShuAuthenticationConfigurer.feiShuOAuth2;
import static cn.tolim.brainid.authentication.mail.configurer.MailOtpAuthenticationConfigurer.mailOtp;
import static cn.tolim.brainid.authentication.sms.configurer.SmsOtpAuthenticationConfigurer.smsOtp;
import static cn.tolim.brainid.communal.constant.AuthnConstants.LOGIN_CONFIG;
import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.DEFAULT_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.FORM_PROTOCOL_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.IDP_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.JWT_PROTOCOL_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.OIDC_PROTOCOL_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.communal.constant.SessionConstants.CURRENT_STATUS;
import static cn.tolim.brainid.core.security.PublicSecretEndpoint.PUBLIC_SECRET_PATH;
import static cn.tolim.brainid.portal.constant.PortalConstants.ACCOUNT_PATH;
import static cn.tolim.brainid.portal.constant.PortalConstants.FORGET_PASSWORD;
import static cn.tolim.brainid.portal.constant.PortalConstants.FORGET_PASSWORD_CODE;
import static cn.tolim.brainid.portal.constant.PortalConstants.PREPARE_FORGET_PASSWORD;
import static cn.tolim.brainid.protocol.core.configurer.AuthenticationUtils.getAuthenticationDetailsSource;
import static cn.tolim.brainid.support.constant.BrainIdConstants.API_PATH;
import static cn.tolim.brainid.support.security.constant.SecurityConstants.FORM_LOGIN;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.security.config.Customizer.withDefaults;

import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.authentication.core.IdentityProviderAuthenticationService;
import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClientRepository;
import cn.tolim.brainid.authentication.core.configurer.IdentityProviderBindAuthenticationConfigurer;
import cn.tolim.brainid.authentication.core.jackjson.AuthenticationJacksonModule;
import cn.tolim.brainid.authentication.dingtalk.configurer.DingTalkAuthenticationConfigurer;
import cn.tolim.brainid.authentication.feishu.configurer.FeiShuAuthenticationConfigurer;
import cn.tolim.brainid.authentication.mail.configurer.MailOtpAuthenticationConfigurer;
import cn.tolim.brainid.authentication.sms.configurer.SmsOtpAuthenticationConfigurer;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.core.message.mail.MailMsgEventPublish;
import cn.tolim.brainid.core.message.sms.SmsMsgEventPublish;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import cn.tolim.brainid.core.security.password.task.PasswordExpireTask;
import cn.tolim.brainid.core.security.password.task.impl.PasswordExpireLockTask;
import cn.tolim.brainid.core.security.password.task.impl.PasswordExpireWarnTask;
import cn.tolim.brainid.core.security.task.UserExpireLockTask;
import cn.tolim.brainid.core.security.task.UserUnlockTask;
import cn.tolim.brainid.portal.authentication.PortalAuthenticationFailureEventListener;
import cn.tolim.brainid.portal.authentication.PortalAuthenticationFailureHandler;
import cn.tolim.brainid.portal.authentication.PortalAuthenticationSuccessHandler;
import cn.tolim.brainid.portal.authentication.PortalLogoutSuccessEventListener;
import cn.tolim.brainid.support.geo.GeoLocationParser;
import cn.tolim.brainid.support.security.authentication.LoginPasswordDecryptingFilter;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetailsSource;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import java.util.ArrayList;
import java.util.List;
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
import org.springframework.security.config.annotation.web.configurers.RequestCacheConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.jackson.SecurityJacksonModules;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

@EnableMethodSecurity
@Configuration(proxyBeanMethods = false)
public class PortalSecurityConfiguration extends AbstractSecurityConfiguration
    implements BeanClassLoaderAware {

  private final AuthenticationFailureHandler failureHandler =
      new PortalAuthenticationFailureHandler();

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

  @RefreshScope
  @Bean(name = IDP_SECURITY_FILTER_CHAIN)
  public SecurityFilterChain idpAuthenticationSecurityFilterChain(HttpSecurity httpSecurity)
      throws Exception {
    WebAuthenticationDetailsSource authenticationDetailsSource =
        getAuthenticationDetailsSource(httpSecurity);
    AuthenticationSuccessHandler successHandler =
        new PortalAuthenticationSuccessHandler(userRepository, auditEventPublish);
    List<RequestMatcher> requestMatchers = new ArrayList<>();

    DingTalkAuthenticationConfigurer dingtalkOauth2 =
        dingTalkOAuth2(
                registeredIdentityProviderClientRepository, identityProviderAuthenticationService)
            .successHandler(successHandler)
            .failureHandler(failureHandler)
            .authenticationDetailsSource(authenticationDetailsSource);
    requestMatchers.add(dingtalkOauth2.getRequestMatcher());
    httpSecurity.with(dingtalkOauth2, configurer -> {});

    FeiShuAuthenticationConfigurer feiShuScanCode =
        feiShuOAuth2(
                registeredIdentityProviderClientRepository, identityProviderAuthenticationService)
            .successHandler(successHandler)
            .failureHandler(failureHandler)
            .authenticationDetailsSource(authenticationDetailsSource);
    requestMatchers.add(feiShuScanCode.getRequestMatcher());
    httpSecurity.with(feiShuScanCode, configurer -> {});

    OrRequestMatcher requestMatcher = new OrRequestMatcher(requestMatchers);
    httpSecurity
        .securityMatcher(requestMatcher)
        .authorizeHttpRequests(registry -> registry.anyRequest().authenticated())
        .securityContext(securityContext())
        .exceptionHandling(withExceptionConfigurerDefaults())
        .csrf(withCsrfConfigurerDefaults(requestMatcher))
        .headers(withHeadersConfigurerDefaults())
        .cors(withCorsConfigurerDefaults())
        .sessionManagement(withSessionManagementConfigurerDefaults());
    return httpSecurity.build();
  }

  @RefreshScope
  @Bean(name = DEFAULT_SECURITY_FILTER_CHAIN)
  @DependsOn({
    IDP_SECURITY_FILTER_CHAIN,
    OIDC_PROTOCOL_SECURITY_FILTER_CHAIN,
    FORM_PROTOCOL_SECURITY_FILTER_CHAIN,
    JWT_PROTOCOL_SECURITY_FILTER_CHAIN
  })
  public SecurityFilterChain securityFilterChain(HttpSecurity httpSecurity) throws Exception {
    WebAuthenticationDetailsSource authenticationDetailsSource =
        getAuthenticationDetailsSource(httpSecurity);
    AuthenticationSuccessHandler successHandler =
        new PortalAuthenticationSuccessHandler(userRepository, auditEventPublish);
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
        .sessionManagement(withSessionManagementConfigurerDefaults())
        .formLogin(form ->
            form.loginProcessingUrl(FORM_LOGIN)
                .successHandler(successHandler)
                .failureHandler(new PortalAuthenticationFailureHandler())
                .authenticationDetailsSource(authenticationDetailsSource))
        .addFilterBefore(
            new LoginPasswordDecryptingFilter(), UsernamePasswordAuthenticationFilter.class);

    MailOtpAuthenticationConfigurer mailOtpAuthenticationConfigurer =
        mailOtp(userRepository, userDetailsService, otpContextHelp)
            .successHandler(successHandler)
            .failureHandler(failureHandler)
            .authenticationDetailsSource(authenticationDetailsSource);
    httpSecurity.with(mailOtpAuthenticationConfigurer, configurer -> {});

    SmsOtpAuthenticationConfigurer smsAuthenticationConfigurer =
        smsOtp(userRepository, userDetailsService, otpContextHelp)
            .successHandler(successHandler)
            .failureHandler(failureHandler)
            .authenticationDetailsSource(authenticationDetailsSource);
    httpSecurity.with(smsAuthenticationConfigurer, configurer -> {});

    IdentityProviderBindAuthenticationConfigurer identityProviderBindAuthenticationConfigurer =
        IdentityProviderBindAuthenticationConfigurer.idpBind(
                identityProviderAuthenticationService, passwordEncoder)
            .successHandler(successHandler)
            .failureHandler(failureHandler)
            .authenticationDetailsSource(authenticationDetailsSource);
    httpSecurity.with(identityProviderBindAuthenticationConfigurer, configurer -> {});
    return httpSecurity.build();
  }

  public Customizer<
          AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry>
      withHttpAuthorizeRequests() {
    return registry -> {
      registry
          .requestMatchers(PathPatternRequestMatcher.pathPattern(GET, LOGIN_CONFIG))
          .permitAll();
      registry.requestMatchers(PathPatternRequestMatcher.pathPattern(POST, FORM_LOGIN)).permitAll();
      registry
          .requestMatchers(PathPatternRequestMatcher.pathPattern(GET, PUBLIC_SECRET_PATH))
          .permitAll();
      registry
          .requestMatchers(PathPatternRequestMatcher.pathPattern(GET, CURRENT_STATUS))
          .permitAll();
      registry
          .requestMatchers(
              PathPatternRequestMatcher.pathPattern(POST, ACCOUNT_PATH + PREPARE_FORGET_PASSWORD))
          .permitAll();
      registry
          .requestMatchers(
              PathPatternRequestMatcher.pathPattern(GET, ACCOUNT_PATH + FORGET_PASSWORD_CODE))
          .permitAll();
      registry
          .requestMatchers(
              PathPatternRequestMatcher.pathPattern(PUT, ACCOUNT_PATH + FORGET_PASSWORD))
          .permitAll();
      registry.anyRequest().authenticated();
    };
  }

  @Bean
  @ConditionalOnMissingBean
  public PortalAuthenticationFailureEventListener authenticationFailureEventListener() {
    return new PortalAuthenticationFailureEventListener();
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
  public PasswordExpireTask passwordExpireLockTask(
      SettingRepository settingRepository, UserRepository userRepository) {
    return new PasswordExpireLockTask(settingRepository, userRepository);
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
  public PasswordExpireTask passwordExpireWarnTask(
      SettingRepository settingRepository,
      UserRepository userRepository,
      MailMsgEventPublish mailMsgEventPublish,
      SmsMsgEventPublish smsMsgEventPublish) {
    return new PasswordExpireWarnTask(
        settingRepository, userRepository, mailMsgEventPublish, smsMsgEventPublish);
  }

  @Bean
  public UserUnlockTask userUnlockTask(UserRepository userRepository) {
    return new UserUnlockTask(userRepository);
  }

  @Bean
  public UserExpireLockTask userExpireLockTask(UserRepository userRepository) {
    return new UserExpireLockTask(userRepository);
  }

  @Bean
  public WebAuthenticationDetailsSource authenticationDetailsSource(
      GeoLocationParser geoLocationParser, UserAgentParser userAgentParser) {
    return new WebAuthenticationDetailsSource(geoLocationParser, userAgentParser);
  }

  private final UserRepository userRepository;

  private final UserDetailsService userDetailsService;

  private final OtpContextHelp otpContextHelp;

  private final PasswordEncoder passwordEncoder;

  private final AuditEventPublish auditEventPublish;

  private final RegisteredIdentityProviderClientRepository
      registeredIdentityProviderClientRepository;
  private final IdentityProviderAuthenticationService identityProviderAuthenticationService;

  private ClassLoader loader;

  @Override
  public void setBeanClassLoader(@NonNull ClassLoader classLoader) {
    this.loader = classLoader;
  }

  public PortalSecurityConfiguration(
      UserAgentParser userAgentParser,
      UserRepository userRepository,
      UserDetailsService userDetailsService,
      OtpContextHelp otpContextHelp,
      PasswordEncoder passwordEncoder,
      AuditEventPublish auditEventPublish,
      SettingRepository settingRepository,
      RegisteredIdentityProviderClientRepository registeredIdentityProviderClientRepository,
      IdentityProviderAuthenticationService identityProviderAuthenticationService) {
    super(userAgentParser, settingRepository);
    this.userRepository = userRepository;
    this.userDetailsService = userDetailsService;
    this.otpContextHelp = otpContextHelp;
    this.passwordEncoder = passwordEncoder;
    this.auditEventPublish = auditEventPublish;
    this.registeredIdentityProviderClientRepository = registeredIdentityProviderClientRepository;
    this.identityProviderAuthenticationService = identityProviderAuthenticationService;
  }
}
