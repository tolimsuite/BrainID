package cn.tolim.brainid.protocol.jwt.configurers;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.JwtEndpointConstants.IDP_JWT_SSO_INITIATOR;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.JwtEndpointConstants.JWT_SSO_PATH;

import cn.tolim.brainid.protocol.core.EndpointMatcher;
import cn.tolim.brainid.protocol.core.configurer.AbstractConfigurer;
import cn.tolim.brainid.protocol.core.configurer.AuthenticationUtils;
import cn.tolim.brainid.protocol.jwt.JwtAuthorizationService;
import cn.tolim.brainid.protocol.jwt.authentication.JwtLoginAuthenticationTokenProvider;
import cn.tolim.brainid.protocol.jwt.endpoint.JwtLoginAuthenticationEndpointFilter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

public class JwtLoginAuthorizationEndpointConfigurer extends AbstractConfigurer {

  private RequestMatcher requestMatcher;

  public JwtLoginAuthorizationEndpointConfigurer(ObjectPostProcessor<Object> objectPostProcessor) {
    super(objectPostProcessor);
  }

  @Override
  public void init(HttpSecurity httpSecurity) {
    JwtAuthorizationService authorizationService =
        JwtAuthenticationUtils.getAuthorizationService(httpSecurity);
    requestMatcher =
        new OrRequestMatcher(
            PathPatternRequestMatcher.pathPattern(HttpMethod.POST, IDP_JWT_SSO_INITIATOR),
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, IDP_JWT_SSO_INITIATOR),
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, JWT_SSO_PATH),
            PathPatternRequestMatcher.pathPattern(HttpMethod.POST, JWT_SSO_PATH));
    httpSecurity.authenticationProvider(
        new JwtLoginAuthenticationTokenProvider(authorizationService));
  }

  @Override
  public void configure(HttpSecurity httpSecurity) {
    AuthenticationManager authenticationManager =
        httpSecurity.getSharedObject(AuthenticationManager.class);
    JwtLoginAuthenticationEndpointFilter jwtLoginAuthenticationEndpointFilter =
        new JwtLoginAuthenticationEndpointFilter(requestMatcher, authenticationManager);
    jwtLoginAuthenticationEndpointFilter.setAuthenticationDetailsSource(
        AuthenticationUtils.getAuthenticationDetailsSource(httpSecurity));
    httpSecurity.addFilterBefore(
        postProcess(jwtLoginAuthenticationEndpointFilter), AuthorizationFilter.class);
  }

  @Override
  public EndpointMatcher getEndpointMatcher() {
    return new EndpointMatcher(this.requestMatcher, true);
  }
}
