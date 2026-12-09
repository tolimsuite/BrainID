package cn.tolim.brainid.protocol.form.configurers;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.FormEndpointConstants.FORM_SSO_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.FormEndpointConstants.IDP_FORM_SSO_INITIATOR;

import cn.tolim.brainid.protocol.core.EndpointMatcher;
import cn.tolim.brainid.protocol.core.configurer.AbstractConfigurer;
import cn.tolim.brainid.protocol.core.configurer.AuthenticationUtils;
import cn.tolim.brainid.protocol.form.FormAuthorizationService;
import cn.tolim.brainid.protocol.form.authentication.FormAuthenticationTokenProvider;
import cn.tolim.brainid.protocol.form.endpoint.FormAuthenticationEndpointFilter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

public class FormAuthenticationEndpointConfigurer extends AbstractConfigurer {
  private RequestMatcher requestMatcher;

  public FormAuthenticationEndpointConfigurer(ObjectPostProcessor<Object> objectPostProcessor) {
    super(objectPostProcessor);
  }

  @Override
  public void init(HttpSecurity httpSecurity) {
    FormAuthorizationService authorizationService =
        FormAuthenticationUtils.getAuthorizationService(httpSecurity);
    requestMatcher =
        new OrRequestMatcher(
            PathPatternRequestMatcher.pathPattern(HttpMethod.POST, IDP_FORM_SSO_INITIATOR),
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, IDP_FORM_SSO_INITIATOR),
            PathPatternRequestMatcher.pathPattern(HttpMethod.POST, FORM_SSO_PATH),
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, FORM_SSO_PATH));
    httpSecurity.authenticationProvider(new FormAuthenticationTokenProvider(authorizationService));
  }

  @Override
  public void configure(HttpSecurity httpSecurity) {
    AuthenticationManager authenticationManager =
        httpSecurity.getSharedObject(AuthenticationManager.class);
    FormAuthenticationEndpointFilter singleSignOnEndpointFilter =
        new FormAuthenticationEndpointFilter(requestMatcher, authenticationManager);
    singleSignOnEndpointFilter.setAuthenticationDetailsSource(
        AuthenticationUtils.getAuthenticationDetailsSource(httpSecurity));
    httpSecurity.addFilterBefore(
        postProcess(singleSignOnEndpointFilter), AuthorizationFilter.class);
  }

  @Override
  public EndpointMatcher getEndpointMatcher() {
    return new EndpointMatcher(this.requestMatcher, true);
  }
}
