package cn.tolim.brainid.core.security.configurer;

import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_BASIC_REMEMBER_ME_VALID_TIME;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_DEFENSE_POLICY_KEY;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_SESSION_MAXIMUM;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_BASIC_SESSION_VALID_TIME;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_BASIC_SESSION_VALID_TIME_MAX;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_BASIC_SESSION_VALID_TIME_MIN;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_BASIC_DEFAULT_SETTINGS;
import static cn.tolim.brainid.core.setting.StorageProviderSettingConstants.STORAGE_PROVIDER_KEY;
import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_CSRF_COOKIE_NAME;
import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_CSRF_HEADER_NAME;
import static org.springframework.security.web.header.writers.XXssProtectionHeaderWriter.HeaderValue.ENABLED_MODE_BLOCK;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptionModule;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.communal.storage.StorageConfig;
import cn.tolim.brainid.core.context.ContextService;
import cn.tolim.brainid.core.setting.SecuritySettingConstants;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.csrf.SpaCsrfTokenRequestHandler;
import cn.tolim.brainid.support.security.redis.PrefixedStringRedisSerializer;
import cn.tolim.brainid.support.security.util.ContentSecurityPolicyUtils;
import com.shapesecurity.salvation2.Directives.SourceExpressionDirective;
import com.shapesecurity.salvation2.FetchDirectiveKind;
import com.shapesecurity.salvation2.Policy;
import com.shapesecurity.salvation2.Values.Host;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.cache.autoconfigure.CacheProperties;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.CorsConfigurer;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.config.annotation.web.configurers.ExceptionHandlingConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.annotation.web.configurers.RememberMeConfigurer;
import org.springframework.security.config.annotation.web.configurers.SecurityContextConfigurer;
import org.springframework.security.config.annotation.web.configurers.SessionManagementConfigurer;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.ExceptionTranslationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.session.SessionInformationExpiredStrategy;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.session.security.web.authentication.SpringSessionRememberMeServices;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

public class DefaultSecurityConfigurers {

  private static final Logger logger = LoggerFactory.getLogger(DefaultSecurityConfigurers.class);

  public DefaultSecurityConfigurers(SettingRepository settingRepository) {
    Assert.notNull(settingRepository, "The settingRepository cannot be null");
    this.settingRepository = settingRepository;
  }

  public Customizer<CorsConfigurer<HttpSecurity>> withCorsConfigurerDefaults() {
    CorsConfiguration configuration = corsConfiguration(firstPartyOrigins());
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", configuration);
    return configurer -> configurer.configurationSource(source);
  }

  static CorsConfiguration corsConfiguration(List<String> allowedOrigins) {
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.applyPermitDefaultValues();
    configuration.setAllowedOrigins(allowedOrigins);
    configuration.setAllowedMethods(
        List.of(
            HttpMethod.GET.name(),
            HttpMethod.HEAD.name(),
            HttpMethod.POST.name(),
            HttpMethod.PUT.name(),
            HttpMethod.PATCH.name(),
            HttpMethod.DELETE.name(),
            HttpMethod.OPTIONS.name()));
    configuration.setAllowCredentials(true);
    return configuration;
  }

  private List<String> firstPartyOrigins() {
    return Stream.of(
            ContextService.getAuthPublicBaseUrl(),
            ContextService.getPortalPublicBaseUrl(),
            ContextService.getMgtPublicBaseUrl(),
            ContextService.getOpenApiPublicBaseUrl())
        .filter(StringUtils::hasText)
        .map(url -> StringUtils.trimTrailingCharacter(url, '/'))
        .distinct()
        .toList();
  }

  public Customizer<HeadersConfigurer<HttpSecurity>> withHeadersConfigurerDefaults() {
    String effectiveContentSecurityPolicy = resolveContentSecurityPolicy();
    return configurer ->
        configurer
            .xssProtection(xssProtection -> xssProtection.headerValue(ENABLED_MODE_BLOCK))
            .contentSecurityPolicy(config -> config.policyDirectives(effectiveContentSecurityPolicy))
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

  public String resolveContentSecurityPolicy() {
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
            : SecuritySettingConstants.SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS.get(
                SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY);
    return withStorageImageHost(contentSecurityPolicy);
  }

  String withStorageImageHost(String contentSecurityPolicy) {
    SettingEntity setting = settingRepository.findByName(STORAGE_PROVIDER_KEY);
    if (Objects.isNull(setting) || !StringUtils.hasText(setting.getValue())) {
      return contentSecurityPolicy;
    }
    try {
      StorageConfig config =
          EncryptionModule.deserializerDecryptWithDefaultTyping()
              .readValue(setting.getValue(), StorageConfig.class);
      if (Objects.isNull(config)
          || Objects.isNull(config.getConfig())
          || !StringUtils.hasText(config.getConfig().getDomain())) {
        return contentSecurityPolicy;
      }
      Policy policy = ContentSecurityPolicyUtils.parse(contentSecurityPolicy);
      SourceExpressionDirective imgSrc =
          policy.getFetchDirective(FetchDirectiveKind.ImgSrc).orElse(null);
      Host host = Host.parseHost(config.getConfig().getDomain().trim()).orElse(null);
      if (Objects.isNull(imgSrc) || Objects.isNull(host)) {
        return contentSecurityPolicy;
      }
      imgSrc.removeHost(host);
      imgSrc.addHost(
          host,
          (severity, message) -> {
            throw new IllegalArgumentException(message);
          });
      return policy.toString();
    } catch (RuntimeException exception) {
      logger.warn(
          Messages.get("log.core.csp.add_img_src_host_failed", exception.getMessage()), exception);
      return contentSecurityPolicy;
    }
  }

  public Customizer<RememberMeConfigurer<HttpSecurity>> withRememberMeConfigurerDefaults() {
    SpringSessionRememberMeServices rememberMeServices = new SpringSessionRememberMeServices();
    rememberMeServices.setAlwaysRemember(false);
    SettingEntity setting = settingRepository.findByName(SECURITY_BASIC_REMEMBER_ME_VALID_TIME);
    String rememberMeValiditySeconds =
        Objects.isNull(setting)
            ? SecuritySettingConstants.SECURITY_BASIC_DEFAULT_SETTINGS.get(
                SECURITY_BASIC_REMEMBER_ME_VALID_TIME)
            : setting.getValue();
    rememberMeServices.setValiditySeconds(Integer.parseInt(rememberMeValiditySeconds));
    return configurer -> configurer.rememberMeServices(rememberMeServices);
  }

  public Customizer<SessionManagementConfigurer<HttpSecurity>>
      withSessionManagementConfigurerDefaults(
          SessionInformationExpiredStrategy expiredSessionStrategy) {
    int maximumSessions = resolveSessionMaximum(settingRepository);
    return configurer -> {
      configurer.sessionFixation().changeSessionId();
      configurer
          .maximumSessions(maximumSessions)
          .expiredSessionStrategy(expiredSessionStrategy);
    };
  }

  public static int resolveSessionMaximum(SettingRepository settingRepository) {
    SettingEntity setting = settingRepository.findByName(SECURITY_SESSION_MAXIMUM);
    String defaultSessionMaximum =
        SecuritySettingConstants.SECURITY_BASIC_DEFAULT_SETTINGS.get(SECURITY_SESSION_MAXIMUM);
    String sessionMaximum =
        Objects.isNull(setting)
            ? defaultSessionMaximum
            : "0".equals(setting.getValue()) ? defaultSessionMaximum : setting.getValue();
    return Integer.parseInt(sessionMaximum);
  }

  public static int resolveSessionValidTime(SettingRepository settingRepository) {
    String defaultSessionValidTime =
        SECURITY_BASIC_DEFAULT_SETTINGS.get(SECURITY_BASIC_SESSION_VALID_TIME);
    SettingEntity setting = settingRepository.findByName(SECURITY_BASIC_SESSION_VALID_TIME);
    String value = Objects.isNull(setting) ? defaultSessionValidTime : setting.getValue();
    try {
      int seconds = Integer.parseInt(value);
      if (seconds < SECURITY_BASIC_SESSION_VALID_TIME_MIN
          || seconds > SECURITY_BASIC_SESSION_VALID_TIME_MAX) {
        return Integer.parseInt(defaultSessionValidTime);
      }
      return seconds;
    } catch (NumberFormatException e) {
      return Integer.parseInt(defaultSessionValidTime);
    }
  }

  public Customizer<ExceptionHandlingConfigurer<HttpSecurity>> withExceptionConfigurerDefaults(
      AuthenticationEntryPoint entryPoint,
      AccessDeniedHandler accessDeniedHandler,
      AuthenticationTrustResolver trustResolver) {
    return configurer -> {
      configurer.authenticationEntryPoint(entryPoint);
      configurer.accessDeniedHandler(accessDeniedHandler);
      configurer.withObjectPostProcessor(
          new ObjectPostProcessor<ExceptionTranslationFilter>() {
            @Override
            public <O extends ExceptionTranslationFilter> O postProcess(O filter) {
              filter.setAuthenticationTrustResolver(trustResolver);
              return filter;
            }
          });
    };
  }

  public static Customizer<CsrfConfigurer<HttpSecurity>> withCsrfConfigurerDefaults(
      RequestMatcher... requestMatcher) {
    return csrf -> {
      CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
      repository.setCookieName(DEFAULT_CSRF_COOKIE_NAME);
      repository.setHeaderName(DEFAULT_CSRF_HEADER_NAME);
      repository.setCookiePath("/");
      repository.setCookieCustomizer(cookie -> cookie.secure(true).sameSite("Lax"));
      csrf.csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler());
      csrf.csrfTokenRepository(repository);
      csrf.ignoringRequestMatchers(requestMatcher);
    };
  }

  public Customizer<SecurityContextConfigurer<HttpSecurity>> securityContext() {
    return configurer -> {};
  }

  protected RedisTemplate<String, String> getStringRedisTemplate(
      @Nullable RedisConnectionFactory connectionFactory, CacheProperties cacheProperties) {
    RedisTemplate<String, String> redisTemplate = new RedisTemplate<>();
    redisTemplate.setConnectionFactory(connectionFactory);
    redisTemplate.setKeySerializer(
        new PrefixedStringRedisSerializer(cacheProperties.getRedis().getKeyPrefix()));
    redisTemplate.setValueSerializer(StringRedisSerializer.UTF_8);
    redisTemplate.afterPropertiesSet();
    return redisTemplate;
  }

  private final SettingRepository settingRepository;
}
