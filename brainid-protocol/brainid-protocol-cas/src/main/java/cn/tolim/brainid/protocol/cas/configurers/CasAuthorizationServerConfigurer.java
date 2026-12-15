package cn.tolim.brainid.protocol.cas.configurers;

import static cn.tolim.brainid.protocol.core.configurer.AuthenticationUtils.getApplicationServiceLoader;

import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.protocol.cas.context.CasAuthorizationServerContextFilter;
import cn.tolim.brainid.protocol.core.EndpointMatcher;
import cn.tolim.brainid.protocol.core.UnauthorizedAuthenticationEntryPoint;
import cn.tolim.brainid.protocol.core.configurer.AbstractConfigurer;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

public final class CasAuthorizationServerConfigurer
    extends AbstractHttpConfigurer<CasAuthorizationServerConfigurer, HttpSecurity> {

  private final Map<Class<? extends AbstractConfigurer>, AbstractConfigurer> configurers =
      createConfigurers();

  private final List<EndpointMatcher> endpointMatchers = new ArrayList<>();

  private final UserAgentParser userAgentParser;

  public CasAuthorizationServerConfigurer(UserAgentParser userAgentParser) {
    this.userAgentParser = userAgentParser;
  }

  public RequestMatcher getEndpointsMatcher() {
    return request ->
        new OrRequestMatcher(
                endpointMatchers.stream().map(EndpointMatcher::getRequestMatcher).toList())
            .matches(request);
  }

  @Override
  public void init(HttpSecurity httpSecurity) {
    this.configurers
        .values()
        .forEach(
            configurer -> {
              configurer.init(httpSecurity);
              endpointMatchers.add(configurer.getEndpointMatcher());
            });
    httpSecurity.exceptionHandling(
        exceptionHandling -> {
          if (exceptionHandling != null) {
            exceptionHandling.authenticationEntryPoint(
                new UnauthorizedAuthenticationEntryPoint(userAgentParser));
          }
        });
  }

  @Override
  public void configure(HttpSecurity httpSecurity) {
    ApplicationServiceLoader applicationServiceLoader = getApplicationServiceLoader(httpSecurity);
    CasAuthorizationServerContextFilter contextFilter =
        new CasAuthorizationServerContextFilter(this.endpointMatchers, applicationServiceLoader);
    httpSecurity.addFilterAfter(
        postProcess(contextFilter), SecurityContextHolderFilter.class);
    this.configurers.values().forEach(configurer -> configurer.configure(httpSecurity));
  }

  private Map<Class<? extends AbstractConfigurer>, AbstractConfigurer> createConfigurers() {
    Map<Class<? extends AbstractConfigurer>, AbstractConfigurer> configurers =
        new LinkedHashMap<>();
    configurers.put(
        CasLoginEndpointConfigurer.class, new CasLoginEndpointConfigurer(this::postProcess));
    configurers.put(
        CasLogoutEndpointConfigurer.class, new CasLogoutEndpointConfigurer(this::postProcess));
    configurers.put(
        CasServiceValidationEndpointConfigurer.class,
        new CasServiceValidationEndpointConfigurer(this::postProcess));
    configurers.put(
        CasProxyEndpointConfigurer.class, new CasProxyEndpointConfigurer(this::postProcess));
    return configurers;
  }
}
