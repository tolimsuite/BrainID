package cn.tolim.brainid.protocol.jwt.configurers;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.JwtEndpointConstants.JWT_SLO_PATH;

import cn.tolim.brainid.protocol.core.EndpointMatcher;
import cn.tolim.brainid.protocol.core.configurer.AbstractConfigurer;
import cn.tolim.brainid.protocol.core.configurer.AuthenticationUtils;
import cn.tolim.brainid.protocol.jwt.authentication.JwtLogoutAuthenticationProvider;
import cn.tolim.brainid.protocol.jwt.endpoint.JwtLogoutAuthenticationEndpointFilter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.authentication.logout.LogoutFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

public class JwtLogoutAuthorizationEndpointConfigurer extends AbstractConfigurer {

  private RequestMatcher requestMatcher;

  public JwtLogoutAuthorizationEndpointConfigurer(ObjectPostProcessor<Object> objectPostProcessor) {
    super(objectPostProcessor);
  }

  @Override
  public void init(HttpSecurity httpSecurity) {
    requestMatcher =
        new OrRequestMatcher(
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, JWT_SLO_PATH),
            PathPatternRequestMatcher.pathPattern(HttpMethod.POST, JWT_SLO_PATH));
    httpSecurity.authenticationProvider(new JwtLogoutAuthenticationProvider());
  }

  @Override
  public void configure(HttpSecurity httpSecurity) {
    AuthenticationManager authenticationManager =
        httpSecurity.getSharedObject(AuthenticationManager.class);
    JwtLogoutAuthenticationEndpointFilter logoutAuthenticationEndpointFilter =
        new JwtLogoutAuthenticationEndpointFilter(requestMatcher, authenticationManager);
    logoutAuthenticationEndpointFilter.setAuthenticationDetailsSource(
        AuthenticationUtils.getAuthenticationDetailsSource(httpSecurity));
    httpSecurity.addFilterBefore(
        postProcess(logoutAuthenticationEndpointFilter), LogoutFilter.class);
  }

  @Override
  public EndpointMatcher getEndpointMatcher() {
    return new EndpointMatcher(this.requestMatcher, false);
  }
}
