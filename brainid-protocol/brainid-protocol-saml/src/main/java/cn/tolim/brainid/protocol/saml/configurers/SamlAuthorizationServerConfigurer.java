package cn.tolim.brainid.protocol.saml.configurers;

import static cn.tolim.brainid.protocol.core.configurer.AuthenticationUtils.getApplicationServiceLoader;

import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.protocol.core.EndpointMatcher;
import cn.tolim.brainid.protocol.core.UnauthorizedAuthenticationEntryPoint;
import cn.tolim.brainid.protocol.core.configurer.AbstractConfigurer;
import cn.tolim.brainid.protocol.saml.context.SamlAuthorizationServerContextFilter;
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

public final class SamlAuthorizationServerConfigurer
    extends AbstractHttpConfigurer<SamlAuthorizationServerConfigurer, HttpSecurity> {

  private final Map<Class<? extends AbstractConfigurer>, AbstractConfigurer> configurers =
      createConfigurers();

  private final List<EndpointMatcher> endpointMatchers = new ArrayList<>();

  private final UserAgentParser userAgentParser;

  public SamlAuthorizationServerConfigurer(UserAgentParser userAgentParser) {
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
    SamlAuthorizationServerContextFilter contextFilter =
        new SamlAuthorizationServerContextFilter(this.endpointMatchers, applicationServiceLoader);
    httpSecurity.addFilterAfter(
        postProcess(contextFilter), SecurityContextHolderFilter.class);
    this.configurers.values().forEach(configurer -> configurer.configure(httpSecurity));
  }

  private Map<Class<? extends AbstractConfigurer>, AbstractConfigurer> createConfigurers() {
    Map<Class<? extends AbstractConfigurer>, AbstractConfigurer> configurers =
        new LinkedHashMap<>();
    configurers.put(
        SamlMetadataEndpointConfigurer.class,
        new SamlMetadataEndpointConfigurer(this::postProcess));
    configurers.put(
        SamlSsoEndpointConfigurer.class,
        new SamlSsoEndpointConfigurer(this::postProcess));
    configurers.put(
        SamlSloEndpointConfigurer.class,
        new SamlSloEndpointConfigurer(this::postProcess));
    configurers.put(
        SamlSloInitEndpointConfigurer.class,
        new SamlSloInitEndpointConfigurer(this::postProcess));
    return configurers;
  }
}
