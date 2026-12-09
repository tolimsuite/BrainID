package cn.tolim.brainid.protocol.oidc.configurers;

import static cn.tolim.brainid.protocol.core.configurer.AuthenticationUtils.getApplicationServiceLoader;
import static cn.tolim.brainid.support.security.util.HttpSecurityConfigUtils.getOptionalBean;

import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.communal.constant.ProtocolConstants;
import cn.tolim.brainid.protocol.core.EndpointMatcher;
import cn.tolim.brainid.protocol.core.UnauthorizedAuthenticationEntryPoint;
import cn.tolim.brainid.protocol.core.configurer.AbstractConfigurer;
import cn.tolim.brainid.protocol.oidc.authentication.ClientAuthenticationRequiredEntryPoint;
import cn.tolim.brainid.protocol.oidc.context.OidcAuthorizationServerContextFilter;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.JWSKeySelector;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.proc.ConfigurableJWTProcessor;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import java.util.*;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.GenericApplicationListenerAdapter;
import org.springframework.context.event.SmartApplicationListener;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.context.DelegatingApplicationListener;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.authorization.web.NimbusJwkSetEndpointFilter;
import org.springframework.security.web.authentication.preauth.AbstractPreAuthenticatedProcessingFilter;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

@SuppressWarnings("AlibabaClassNamingShouldBeCamel")
public final class OAuth2AuthorizationServerConfigurer
    extends AbstractHttpConfigurer<OAuth2AuthorizationServerConfigurer, HttpSecurity> {

  private final Map<Class<? extends AbstractConfigurer>, AbstractConfigurer> configurers =
      createConfigurers();

  private final List<EndpointMatcher> endpointMatchers = new ArrayList<>();

  public RequestMatcher getEndpointsMatcher() {

    return request ->
        new OrRequestMatcher(
                endpointMatchers.stream().map(EndpointMatcher::getRequestMatcher).toList())
            .matches(request);
  }

  @Override
  public void init(HttpSecurity httpSecurity) {
    initSessionRegistry(httpSecurity);
    this.configurers
        .values()
        .forEach(configurer -> {
          configurer.init(httpSecurity);
          this.endpointMatchers.add(configurer.getEndpointMatcher());
        });

    this.endpointMatchers.add(
        new EndpointMatcher(
            PathPatternRequestMatcher.pathPattern(
                HttpMethod.GET, ProtocolConstants.OidcEndpointConstants.JWK_SET_ENDPOINT),
            false));

    httpSecurity.exceptionHandling(exceptionHandling -> {
      if (exceptionHandling != null) {

        exceptionHandling.defaultAuthenticationEntryPointFor(
            new UnauthorizedAuthenticationEntryPoint(userAgentParser),
            new OrRequestMatcher(getRequestMatcher(OAuth2AuthorizationEndpointConfigurer.class)));
        exceptionHandling.defaultAuthenticationEntryPointFor(
            new ClientAuthenticationRequiredEntryPoint(userAgentParser),
            new OrRequestMatcher(
                getRequestMatcher(OAuth2TokenEndpointConfigurer.class),
                getRequestMatcher(OAuth2TokenIntrospectionEndpointConfigurer.class),
                getRequestMatcher(OAuth2TokenRevocationEndpointConfigurer.class),
                getRequestMatcher(OAuth2DeviceAuthorizationEndpointConfigurer.class)));
      }
    });
  }

  @Override
  public void configure(HttpSecurity httpSecurity) {

    ApplicationServiceLoader applicationServiceLoader = getApplicationServiceLoader(httpSecurity);
    OidcAuthorizationServerContextFilter oidcAuthorizationServerContextFilter =
        new OidcAuthorizationServerContextFilter(this.endpointMatchers, applicationServiceLoader);
    httpSecurity.addFilterAfter(
        postProcess(oidcAuthorizationServerContextFilter), SecurityContextHolderFilter.class);
    this.configurers.values().forEach(configurer -> configurer.configure(httpSecurity));

    NimbusJwkSetEndpointFilter jwkSetEndpointFilter =
        new NimbusJwkSetEndpointFilter(
            OAuth2ConfigurerUtils.getJwkSource(httpSecurity),
            ProtocolConstants.OidcEndpointConstants.JWK_SET_ENDPOINT);
    httpSecurity.addFilterBefore(
        postProcess(jwkSetEndpointFilter), AbstractPreAuthenticatedProcessingFilter.class);
  }

  private static void initSessionRegistry(HttpSecurity httpSecurity) {
    SessionRegistry sessionRegistry = getOptionalBean(httpSecurity, SessionRegistry.class);
    if (sessionRegistry == null) {
      sessionRegistry = new SessionRegistryImpl();
      registerDelegateApplicationListener(httpSecurity, (SessionRegistryImpl) sessionRegistry);
    }
    httpSecurity.setSharedObject(SessionRegistry.class, sessionRegistry);
  }

  public static JwtDecoder jwtDecoder(JWKSource<SecurityContext> jwkSource) {
    Set<JWSAlgorithm> jwsAlgs = new HashSet<>();
    jwsAlgs.addAll(JWSAlgorithm.Family.RSA);
    jwsAlgs.addAll(JWSAlgorithm.Family.EC);
    jwsAlgs.addAll(JWSAlgorithm.Family.HMAC_SHA);
    ConfigurableJWTProcessor<SecurityContext> jwtProcessor = new DefaultJWTProcessor<>();
    JWSKeySelector<SecurityContext> jwsKeySelector =
        new JWSVerificationKeySelector<>(jwsAlgs, jwkSource);
    jwtProcessor.setJWSKeySelector(jwsKeySelector);

    jwtProcessor.setJWTClaimsSetVerifier((claims, context) -> {});
    return new NimbusJwtDecoder(jwtProcessor);
  }

  private static void registerDelegateApplicationListener(
      HttpSecurity httpSecurity, ApplicationListener<?> delegate) {
    DelegatingApplicationListener delegatingApplicationListener =
        getOptionalBean(httpSecurity, DelegatingApplicationListener.class);
    if (delegatingApplicationListener == null) {
      return;
    }
    SmartApplicationListener smartListener = new GenericApplicationListenerAdapter(delegate);
    delegatingApplicationListener.addListener(smartListener);
  }

  private <T extends AbstractConfigurer> RequestMatcher getRequestMatcher(Class<T> configurerType) {
    T configurer = getConfigurer(configurerType);
    return configurer != null ? configurer.getEndpointMatcher().getRequestMatcher() : null;
  }

  private <T> T getConfigurer(Class<T> type) {
    return (T) this.configurers.get(type);
  }

  private Map<Class<? extends AbstractConfigurer>, AbstractConfigurer> createConfigurers() {

    Map<Class<? extends AbstractConfigurer>, AbstractConfigurer> configurers =
        new LinkedHashMap<>();

    configurers.put(
        OAuth2ClientAuthenticationConfigurer.class,
        new OAuth2ClientAuthenticationConfigurer(this::postProcess));

    configurers.put(
        OAuth2AuthorizationEndpointConfigurer.class,
        new OAuth2AuthorizationEndpointConfigurer(this::postProcess));

    configurers.put(
        OAuth2TokenEndpointConfigurer.class, new OAuth2TokenEndpointConfigurer(this::postProcess));

    configurers.put(
        OAuth2TokenIntrospectionEndpointConfigurer.class,
        new OAuth2TokenIntrospectionEndpointConfigurer(this::postProcess));

    configurers.put(
        OAuth2TokenRevocationEndpointConfigurer.class,
        new OAuth2TokenRevocationEndpointConfigurer(this::postProcess));

    configurers.put(
        OAuth2DeviceAuthorizationEndpointConfigurer.class,
        new OAuth2DeviceAuthorizationEndpointConfigurer(this::postProcess));

    configurers.put(
        OAuth2DeviceVerificationEndpointConfigurer.class,
        new OAuth2DeviceVerificationEndpointConfigurer(this::postProcess));

    configurers.put(
        OidcProviderConfigurationEndpointConfigurer.class,
        new OidcProviderConfigurationEndpointConfigurer(this::postProcess));

    configurers.put(
        OidcLogoutEndpointConfigurer.class, new OidcLogoutEndpointConfigurer(this::postProcess));

    configurers.put(
        OidcUserInfoEndpointConfigurer.class,
        new OidcUserInfoEndpointConfigurer(this::postProcess));

    return configurers;
  }

  private final UserAgentParser userAgentParser;

  public OAuth2AuthorizationServerConfigurer(UserAgentParser userAgentParser) {
    this.userAgentParser = userAgentParser;
  }
}
