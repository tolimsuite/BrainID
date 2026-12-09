package cn.tolim.brainid.protocol.oidc.configurers;

import static cn.tolim.brainid.protocol.oidc.constant.OidcProtocolConstants.OIDC_ERROR_URI;

import cn.tolim.brainid.communal.constant.ProtocolConstants;
import cn.tolim.brainid.protocol.core.EndpointMatcher;
import cn.tolim.brainid.protocol.core.configurer.AbstractConfigurer;
import cn.tolim.brainid.protocol.oidc.authorization.client.OidcConfigRegisteredClientRepositoryWrapper;
import cn.tolim.brainid.support.security.crypto.password.NoOpPasswordEncoder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.http.converter.OAuth2ErrorHttpMessageConverter;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.authentication.ClientSecretAuthenticationProvider;
import org.springframework.security.oauth2.server.authorization.authentication.JwtClientAssertionAuthenticationProvider;
import org.springframework.security.oauth2.server.authorization.authentication.PublicClientAuthenticationProvider;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.web.OAuth2ClientAuthenticationFilter;
import org.springframework.security.oauth2.server.authorization.web.authentication.*;
import org.springframework.security.web.authentication.AuthenticationConverter;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.DelegatingAuthenticationConverter;
import org.springframework.security.web.authentication.preauth.AbstractPreAuthenticatedProcessingFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

@SuppressWarnings("AlibabaClassNamingShouldBeCamel")
public final class OAuth2ClientAuthenticationConfigurer extends AbstractConfigurer {

  private RequestMatcher requestMatcher;

  private final AuthenticationFailureHandler authenticationFailureHandler =
      this::onAuthenticationFailure;

  private final HttpMessageConverter<OAuth2Error> errorHttpResponseConverter =
      new OAuth2ErrorHttpMessageConverter();

  OAuth2ClientAuthenticationConfigurer(ObjectPostProcessor<Object> objectPostProcessor) {
    super(objectPostProcessor);
  }

  @Override
  public void init(HttpSecurity httpSecurity) {
    this.requestMatcher =
        new OrRequestMatcher(
            PathPatternRequestMatcher.pathPattern(
                HttpMethod.POST, ProtocolConstants.OidcEndpointConstants.TOKEN_ENDPOINT),
            PathPatternRequestMatcher.pathPattern(
                HttpMethod.POST,
                ProtocolConstants.OidcEndpointConstants.TOKEN_INTROSPECTION_ENDPOINT),
            PathPatternRequestMatcher.pathPattern(
                HttpMethod.POST, ProtocolConstants.OidcEndpointConstants.TOKEN_REVOCATION_ENDPOINT),
            PathPatternRequestMatcher.pathPattern(
                HttpMethod.POST,
                ProtocolConstants.OidcEndpointConstants.DEVICE_AUTHORIZATION_ENDPOINT));

    List<AuthenticationProvider> authenticationProviders =
        createDefaultAuthenticationProviders(httpSecurity);
    authenticationProviders.forEach(authenticationProvider ->
        httpSecurity.authenticationProvider(postProcess(authenticationProvider)));
  }

  @Override
  public void configure(HttpSecurity httpSecurity) {
    AuthenticationManager authenticationManager =
        httpSecurity.getSharedObject(AuthenticationManager.class);
    OAuth2ClientAuthenticationFilter clientAuthenticationFilter =
        new OAuth2ClientAuthenticationFilter(authenticationManager, this.requestMatcher);
    clientAuthenticationFilter.setAuthenticationFailureHandler(authenticationFailureHandler);

    List<AuthenticationConverter> authenticationConverters =
        createDefaultAuthenticationConverters();
    clientAuthenticationFilter.setAuthenticationConverter(
        new DelegatingAuthenticationConverter(authenticationConverters));
    httpSecurity.addFilterAfter(
        postProcess(clientAuthenticationFilter), AbstractPreAuthenticatedProcessingFilter.class);
  }

  @Override
  public EndpointMatcher getEndpointMatcher() {
    return new EndpointMatcher(this.requestMatcher, false);
  }

  private static List<AuthenticationConverter> createDefaultAuthenticationConverters() {
    List<AuthenticationConverter> authenticationConverters = new ArrayList<>();

    authenticationConverters.add(new JwtClientAssertionAuthenticationConverter());

    authenticationConverters.add(new ClientSecretBasicAuthenticationConverter());

    authenticationConverters.add(new ClientSecretPostAuthenticationConverter());

    authenticationConverters.add(new PublicClientAuthenticationConverter());
    return authenticationConverters;
  }

  private static List<AuthenticationProvider> createDefaultAuthenticationProviders(
      HttpSecurity httpSecurity) {
    List<AuthenticationProvider> authenticationProviders = new ArrayList<>();

    RegisteredClientRepository registeredClientRepository =
        new OidcConfigRegisteredClientRepositoryWrapper(
            OAuth2ConfigurerUtils.getRegisteredClientRepository(httpSecurity));
    OAuth2AuthorizationService authorizationService =
        OAuth2ConfigurerUtils.getAuthorizationService(httpSecurity);

    JwtClientAssertionAuthenticationProvider jwtClientAssertionAuthenticationProvider =
        new JwtClientAssertionAuthenticationProvider(
            registeredClientRepository, authorizationService);
    authenticationProviders.add(jwtClientAssertionAuthenticationProvider);

    ClientSecretAuthenticationProvider clientSecretAuthenticationProvider =
        new ClientSecretAuthenticationProvider(registeredClientRepository, authorizationService);

    clientSecretAuthenticationProvider.setPasswordEncoder(NoOpPasswordEncoder.getInstance());
    authenticationProviders.add(clientSecretAuthenticationProvider);

    PublicClientAuthenticationProvider publicClientAuthenticationProvider =
        new PublicClientAuthenticationProvider(registeredClientRepository, authorizationService);
    authenticationProviders.add(publicClientAuthenticationProvider);

    return authenticationProviders;
  }

  private void onAuthenticationFailure(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
      throws IOException {

    SecurityContextHolder.clearContext();

    OAuth2Error error = ((OAuth2AuthenticationException) exception).getError();
    ServletServerHttpResponse httpResponse = new ServletServerHttpResponse(response);
    if (OAuth2ErrorCodes.INVALID_CLIENT.equals(error.getErrorCode())) {
      httpResponse.setStatusCode(HttpStatus.UNAUTHORIZED);
      error =
          new OAuth2Error(
              error.getErrorCode(),
              "Client authentication failed. Either the client or the client credentials are"
                  + " invalid.",
              OIDC_ERROR_URI);
    } else {
      httpResponse.setStatusCode(HttpStatus.BAD_REQUEST);
    }
    this.errorHttpResponseConverter.write(error, null, httpResponse);
  }
}
