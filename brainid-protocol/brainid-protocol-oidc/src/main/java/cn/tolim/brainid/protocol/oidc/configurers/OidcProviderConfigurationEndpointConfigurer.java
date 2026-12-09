package cn.tolim.brainid.protocol.oidc.configurers;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.OidcEndpointConstants.WELL_KNOWN_OPENID_CONFIGURATION;

import cn.tolim.brainid.protocol.core.EndpointMatcher;
import cn.tolim.brainid.protocol.core.configurer.AbstractConfigurer;
import cn.tolim.brainid.protocol.oidc.endpoint.OidcProviderConfigurationEndpointFilter;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.authentication.preauth.AbstractPreAuthenticatedProcessingFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

public final class OidcProviderConfigurationEndpointConfigurer extends AbstractConfigurer {

  private RequestMatcher requestMatcher;

  OidcProviderConfigurationEndpointConfigurer(ObjectPostProcessor<Object> objectPostProcessor) {
    super(objectPostProcessor);
  }

  @Override
  public void init(HttpSecurity httpSecurity) {
    this.requestMatcher =
        PathPatternRequestMatcher.pathPattern(HttpMethod.GET, WELL_KNOWN_OPENID_CONFIGURATION);
  }

  @Override
  public void configure(HttpSecurity httpSecurity) {
    OidcProviderConfigurationEndpointFilter oidcProviderConfigurationEndpointFilter =
        new OidcProviderConfigurationEndpointFilter(this.requestMatcher);
    httpSecurity.addFilterBefore(
        postProcess(oidcProviderConfigurationEndpointFilter),
        AbstractPreAuthenticatedProcessingFilter.class);
  }

  @Override
  public EndpointMatcher getEndpointMatcher() {
    return new EndpointMatcher(this.requestMatcher, false);
  }
}
