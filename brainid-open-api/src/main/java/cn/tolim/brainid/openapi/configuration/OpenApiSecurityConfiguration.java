package cn.tolim.brainid.openapi.configuration;

import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.DEFAULT_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.openapi.constant.OpenApiV1Constants.AUTH_PATH;
import static cn.tolim.brainid.openapi.constant.OpenApiV1Constants.OPEN_API_V1_PATH;

import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.openapi.authorization.AccessTokenAuthenticationEntryPoint;
import cn.tolim.brainid.openapi.authorization.AccessTokenAuthenticationFilter;
import cn.tolim.brainid.openapi.authorization.AccessTokenAuthenticationProvider;
import cn.tolim.brainid.openapi.authorization.store.AccessTokenStore;
import cn.tolim.brainid.openapi.authorization.store.RedisAccessTokenStore;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

@EnableMethodSecurity
@Configuration
public class OpenApiSecurityConfiguration {

  @Bean(name = DEFAULT_SECURITY_FILTER_CHAIN)
  public SecurityFilterChain securityFilterChain(
      HttpSecurity http, AccessTokenStore accessTokenStore, AppRepository appRepository)
      throws Exception {
    ProviderManager providerManager =
        new ProviderManager(
            new AccessTokenAuthenticationProvider(accessTokenStore, appRepository));
    http.securityMatcher(OPEN_API_V1_PATH + "/**");
    http.authorizeHttpRequests(registry -> {
      registry
          .requestMatchers(PathPatternRequestMatcher.pathPattern(AUTH_PATH + "/access_token"))
          .permitAll();
      registry.anyRequest().authenticated();
    });

    http.csrf(AbstractHttpConfigurer::disable);

    http.cors(AbstractHttpConfigurer::disable);

    http.sessionManagement(httpSecuritySessionManagementConfigurer ->
        httpSecuritySessionManagementConfigurer.sessionCreationPolicy(
            SessionCreationPolicy.STATELESS));

    http.exceptionHandling(httpSecurityExceptionHandlingConfigurer ->
        httpSecurityExceptionHandlingConfigurer.authenticationEntryPoint(
            new AccessTokenAuthenticationEntryPoint(userAgentParser)));
    http.addFilterBefore(
        new AccessTokenAuthenticationFilter(providerManager), BasicAuthenticationFilter.class);
    return http.build();
  }

  @Bean
  public AccessTokenStore tokenStore(RedisTemplate<Object, Object> redisTemplate) {
    return new RedisAccessTokenStore(redisTemplate);
  }

  private final UserAgentParser userAgentParser;

  public OpenApiSecurityConfiguration(UserAgentParser userAgentParser) {
    this.userAgentParser = userAgentParser;
  }
}
