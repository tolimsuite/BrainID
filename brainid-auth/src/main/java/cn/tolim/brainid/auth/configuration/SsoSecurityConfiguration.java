package cn.tolim.brainid.auth.configuration;

import static cn.tolim.brainid.authentication.dingtalk.configurer.DingTalkAuthenticationConfigurer.dingTalkOAuth2;
import static cn.tolim.brainid.authentication.feishu.configurer.FeiShuAuthenticationConfigurer.feiShuOAuth2;
import static cn.tolim.brainid.authentication.mail.configurer.MailOtpAuthenticationConfigurer.mailOtp;
import static cn.tolim.brainid.authentication.sms.configurer.SmsOtpAuthenticationConfigurer.smsOtp;
import static cn.tolim.brainid.auth.constant.AuthConstants.ACCOUNT_PATH;
import static cn.tolim.brainid.auth.constant.AuthConstants.FORGET_PASSWORD;
import static cn.tolim.brainid.auth.constant.AuthConstants.FORGET_PASSWORD_CODE;
import static cn.tolim.brainid.auth.constant.AuthConstants.PREPARE_FORGET_PASSWORD;
import static cn.tolim.brainid.communal.constant.AuthnConstants.AUTHN_PATH;
import static cn.tolim.brainid.communal.constant.AuthnConstants.LOGIN_CONFIG;
import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.DEFAULT_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.OIDC_PROTOCOL_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.communal.constant.SessionConstants.CURRENT_STATUS;
import static cn.tolim.brainid.core.security.PublicSecretEndpoint.PUBLIC_SECRET_PATH;
import static cn.tolim.brainid.protocol.core.configurer.AuthenticationUtils.getAuthenticationDetailsSource;
import static cn.tolim.brainid.support.constant.BrainIdConstants.API_PATH;
import static cn.tolim.brainid.support.security.constant.SecurityConstants.FORM_LOGIN;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.auth.authentication.AuthenticationRateLimitFilter;
import cn.tolim.brainid.auth.authentication.AuthenticationPolicyEvaluator;
import cn.tolim.brainid.auth.authentication.SsoAuthenticationFailureEventListener;
import cn.tolim.brainid.auth.authentication.SsoAuthenticationSuccessHandler;
import cn.tolim.brainid.auth.mfa.MfaChallengeService;
import cn.tolim.brainid.auth.authentication.SsoAuthenticationFailureHandler;
import cn.tolim.brainid.auth.authentication.SsoLogoutSuccessEventListener;
import cn.tolim.brainid.auth.configuration.security.AbstractSecurityConfiguration;
import cn.tolim.brainid.auth.configuration.security.SsoSessionJacksonModule;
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
import cn.tolim.brainid.core.security.filter.ContentSecurityPolicyFilter;
import cn.tolim.brainid.core.security.password.task.PasswordExpireTask;
import cn.tolim.brainid.core.security.password.task.impl.PasswordExpireLockTask;
import cn.tolim.brainid.core.security.password.task.impl.PasswordExpireWarnTask;
import cn.tolim.brainid.core.security.task.UserExpireLockTask;
import cn.tolim.brainid.core.security.task.UserUnlockTask;
import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.geo.GeoLocationParser;
import cn.tolim.brainid.support.security.authentication.LoginPasswordDecryptingFilter;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetailsSource;
import cn.tolim.brainid.support.security.web.ClientIpResolver;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.cache.autoconfigure.CacheProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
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
import org.springframework.security.web.authentication.RememberMeServices;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

@EnableMethodSecurity
@Configuration(proxyBeanMethods = false)
public class SsoSecurityConfiguration extends AbstractSecurityConfiguration
    implements BeanClassLoaderAware {

  @Value("${server.servlet.session.cookie.domain:}")
  private String sessionCookieDomain;

  private final AuthenticationFailureHandler failureHandler =
      new SsoAuthenticationFailureHandler();

  @Bean
  public SsoAuthenticationSuccessHandler authenticationSuccessHandler(
      AuthenticationPolicyEvaluator authenticationPolicyEvaluator,
      MfaChallengeService mfaChallengeService,
      RememberMeServices rememberMeServices) {
    return new SsoAuthenticationSuccessHandler(
        userRepository,
        auditEventPublish,
        this.sessionCookieDomain,
        authenticationPolicyEvaluator,
        mfaChallengeService,
        rememberMeServices);
  }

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
  @DependsOn({OIDC_PROTOCOL_SECURITY_FILTER_CHAIN})
  public SecurityFilterChain securityFilterChain(
      HttpSecurity httpSecurity, SsoAuthenticationSuccessHandler successHandler) throws Exception {
    WebAuthenticationDetailsSource authenticationDetailsSource =
        getAuthenticationDetailsSource(httpSecurity);
    httpSecurity
        .securityMatcher(API_PATH + "/**")
        .authorizeHttpRequests(withHttpAuthorizeRequests())
        .securityContext(securityContext())
        .requestCache(withRequestCacheConfigurer())
        .exceptionHandling(withExceptionConfigurerDefaults())
        .rememberMe(configurer -> configurer.rememberMeServices(rememberMeServices))
        .csrf(withCsrfConfigurerDefaults())
        .headers(withHeadersConfigurerDefaults())
        .cors(withCorsConfigurerDefaults())
        .logout(withLogoutConfigurerDefaults())
        .sessionManagement(withSessionManagementConfigurerDefaults())
        .formLogin(
            form ->
                form.loginProcessingUrl(FORM_LOGIN)
                    .successHandler(successHandler)
                    .failureHandler(failureHandler)
                    .authenticationDetailsSource(authenticationDetailsSource))
        .addFilterBefore(
            new LoginPasswordDecryptingFilter(), UsernamePasswordAuthenticationFilter.class)
        .addFilterBefore(
            new AuthenticationRateLimitFilter(
                redisTemplate, cacheProperties, supportProperties, clientIpResolver),
            LoginPasswordDecryptingFilter.class);

    DingTalkAuthenticationConfigurer dingtalkOauth2 =
        dingTalkOAuth2(
                registeredIdentityProviderClientRepository, identityProviderAuthenticationService)
            .successHandler(successHandler)
            .failureHandler(failureHandler)
            .authenticationDetailsSource(authenticationDetailsSource);
    httpSecurity.with(dingtalkOauth2, configurer -> {});

    FeiShuAuthenticationConfigurer feiShuScanCode =
        feiShuOAuth2(
                registeredIdentityProviderClientRepository, identityProviderAuthenticationService)
            .successHandler(successHandler)
            .failureHandler(failureHandler)
            .authenticationDetailsSource(authenticationDetailsSource);
    httpSecurity.with(feiShuScanCode, configurer -> {});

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
              PathPatternRequestMatcher.pathPattern(
                  POST, ACCOUNT_PATH + PREPARE_FORGET_PASSWORD))
          .permitAll();
      registry
          .requestMatchers(
              PathPatternRequestMatcher.pathPattern(GET, ACCOUNT_PATH + FORGET_PASSWORD_CODE))
          .permitAll();
      registry
          .requestMatchers(
              PathPatternRequestMatcher.pathPattern(PUT, ACCOUNT_PATH + FORGET_PASSWORD))
          .permitAll();
      registry
          .requestMatchers(PathPatternRequestMatcher.pathPattern(GET, AUTHN_PATH + "/**"))
          .permitAll();
      registry
          .requestMatchers(PathPatternRequestMatcher.pathPattern(API_PATH + "/login"))
          .permitAll();
      registry
          .requestMatchers(PathPatternRequestMatcher.pathPattern(API_PATH + "/login/**"))
          .permitAll();
      registry.anyRequest().authenticated();
    };
  }

  @Bean
  @ConditionalOnMissingBean
  public SsoAuthenticationFailureEventListener authenticationFailureEventListener() {
    return new SsoAuthenticationFailureEventListener();
  }

  @Bean
  @ConditionalOnMissingBean
  public SsoLogoutSuccessEventListener logoutSuccessEventListener() {
    return new SsoLogoutSuccessEventListener();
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
            .addModules(new SsoSessionJacksonModule())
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

  private final UserDetailsService userDetailsService;

  private final OtpContextHelp otpContextHelp;

  private final PasswordEncoder passwordEncoder;

  private final AuditEventPublish auditEventPublish;

  private final RegisteredIdentityProviderClientRepository
      registeredIdentityProviderClientRepository;

  private final IdentityProviderAuthenticationService identityProviderAuthenticationService;

  private final StringRedisTemplate redisTemplate;

  private final CacheProperties cacheProperties;

  private final SupportProperties supportProperties;

  private final ClientIpResolver clientIpResolver;

  private final RememberMeServices rememberMeServices;

  public SsoSecurityConfiguration(
      UserAgentParser userAgentParser,
      UserRepository userRepository,
      UserDetailsService userDetailsService,
      OtpContextHelp otpContextHelp,
      PasswordEncoder passwordEncoder,
      AuditEventPublish auditEventPublish,
      SettingRepository settingRepository,
      RegisteredIdentityProviderClientRepository registeredIdentityProviderClientRepository,
      IdentityProviderAuthenticationService identityProviderAuthenticationService,
      StringRedisTemplate redisTemplate,
      CacheProperties cacheProperties,
      SupportProperties supportProperties,
      ClientIpResolver clientIpResolver,
      RememberMeServices rememberMeServices) {
    super(userAgentParser, settingRepository);
    this.userRepository = userRepository;
    this.userDetailsService = userDetailsService;
    this.otpContextHelp = otpContextHelp;
    this.passwordEncoder = passwordEncoder;
    this.auditEventPublish = auditEventPublish;
    this.registeredIdentityProviderClientRepository = registeredIdentityProviderClientRepository;
    this.identityProviderAuthenticationService = identityProviderAuthenticationService;
    this.redisTemplate = redisTemplate;
    this.cacheProperties = cacheProperties;
    this.supportProperties = supportProperties;
    this.clientIpResolver = clientIpResolver;
    this.rememberMeServices = rememberMeServices;
  }
}
