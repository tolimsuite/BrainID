package cn.tolim.brainid.protocol.oidc.configurers;

import static cn.tolim.brainid.protocol.oidc.constant.OidcProtocolConstants.OIDC_ERROR_URI;

import cn.tolim.brainid.communal.constant.ProtocolConstants;
import cn.tolim.brainid.protocol.core.EndpointMatcher;
import cn.tolim.brainid.protocol.core.configurer.AbstractConfigurer;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.*;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.http.converter.OAuth2ErrorHttpMessageConverter;
import org.springframework.security.oauth2.server.authorization.oidc.authentication.OidcUserInfoAuthenticationProvider;
import org.springframework.security.oauth2.server.authorization.oidc.authentication.OidcUserInfoAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.oidc.web.OidcUserInfoEndpointFilter;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.AuthenticationConverter;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.DelegatingAuthenticationConverter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

public final class OidcUserInfoEndpointConfigurer extends AbstractConfigurer {

  private RequestMatcher requestMatcher;

  private final AuthenticationFailureHandler authenticationFailureHandler =
      new AuthenticationFailureHandler() {

        private final HttpMessageConverter<OAuth2Error> errorHttpResponseConverter =
            new OAuth2ErrorHttpMessageConverter();

        @Override
        public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception)
            throws IOException, ServletException {

          OAuth2Error error = ((OAuth2AuthenticationException) exception).getError();
          HttpStatus httpStatus = HttpStatus.BAD_REQUEST;
          if (error.getErrorCode().equals(OAuth2ErrorCodes.INVALID_TOKEN)) {
            httpStatus = HttpStatus.UNAUTHORIZED;
          } else if (error.getErrorCode().equals(OAuth2ErrorCodes.INSUFFICIENT_SCOPE)) {
            httpStatus = HttpStatus.FORBIDDEN;
          }
          OAuth2Error responseError =
              new OAuth2Error(error.getErrorCode(), error.getDescription(), OIDC_ERROR_URI);
          ServletServerHttpResponse httpResponse = new ServletServerHttpResponse(response);
          httpResponse.setStatusCode(httpStatus);
          this.errorHttpResponseConverter.write(responseError, null, httpResponse);
        }
      };

  OidcUserInfoEndpointConfigurer(ObjectPostProcessor<Object> objectPostProcessor) {
    super(objectPostProcessor);
  }

  @Override
  public void init(HttpSecurity httpSecurity) {
    this.requestMatcher =
        new OrRequestMatcher(
            PathPatternRequestMatcher.pathPattern(
                HttpMethod.GET, ProtocolConstants.OidcEndpointConstants.OIDC_USER_INFO_ENDPOINT),
            PathPatternRequestMatcher.pathPattern(
                HttpMethod.POST, ProtocolConstants.OidcEndpointConstants.OIDC_USER_INFO_ENDPOINT));

    List<AuthenticationProvider> authenticationProviders =
        createDefaultAuthenticationProviders(httpSecurity);
    authenticationProviders.forEach(authenticationProvider ->
        httpSecurity.authenticationProvider(postProcess(authenticationProvider)));
  }

  @Override
  public void configure(HttpSecurity httpSecurity) {
    AuthenticationManager authenticationManager =
        httpSecurity.getSharedObject(AuthenticationManager.class);

    OidcUserInfoEndpointFilter oidcUserInfoEndpointFilter =
        new OidcUserInfoEndpointFilter(
            authenticationManager, ProtocolConstants.OidcEndpointConstants.OIDC_USER_INFO_ENDPOINT);
    oidcUserInfoEndpointFilter.setAuthenticationFailureHandler(this.authenticationFailureHandler);

    List<AuthenticationConverter> authenticationConverters =
        createDefaultAuthenticationConverters();
    oidcUserInfoEndpointFilter.setAuthenticationConverter(
        new DelegatingAuthenticationConverter(authenticationConverters));
    httpSecurity.addFilterAfter(postProcess(oidcUserInfoEndpointFilter), AuthorizationFilter.class);
  }

  private static List<AuthenticationConverter> createDefaultAuthenticationConverters() {
    List<AuthenticationConverter> authenticationConverters = new ArrayList<>();
    authenticationConverters.add(request -> {
      Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
      return new OidcUserInfoAuthenticationToken(authentication);
    });
    return authenticationConverters;
  }

  private List<AuthenticationProvider> createDefaultAuthenticationProviders(
      HttpSecurity httpSecurity) {
    List<AuthenticationProvider> authenticationProviders = new ArrayList<>();
    OidcUserInfoAuthenticationProvider oidcUserInfoAuthenticationProvider =
        new OidcUserInfoAuthenticationProvider(
            OAuth2ConfigurerUtils.getAuthorizationService(httpSecurity));
    authenticationProviders.add(oidcUserInfoAuthenticationProvider);
    return authenticationProviders;
  }

  @Override
  public EndpointMatcher getEndpointMatcher() {
    return new EndpointMatcher(this.requestMatcher, false);
  }
}
