package cn.tolim.brainid.protocol.jwt.endpoint;

import static cn.tolim.brainid.protocol.jwt.constant.JwtProtocolConstants.JWT_ERROR_URI;

import cn.tolim.brainid.protocol.jwt.authentication.JwtAuthenticationFailureHandler;
import cn.tolim.brainid.protocol.jwt.authentication.JwtLogoutAuthenticationToken;
import cn.tolim.brainid.protocol.jwt.endpoint.authentication.JwtLogoutAuthenticationConverter;
import cn.tolim.brainid.protocol.jwt.exception.JwtAuthenticationException;
import cn.tolim.brainid.protocol.jwt.exception.JwtError;
import cn.tolim.brainid.protocol.jwt.exception.JwtErrorCodes;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.authentication.AuthenticationProvider;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.jspecify.annotations.NonNull;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.AuthenticationDetailsSource;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.DefaultRedirectStrategy;
import org.springframework.security.web.RedirectStrategy;
import org.springframework.security.web.authentication.AuthenticationConverter;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UriComponentsBuilder;

public final class JwtLogoutAuthenticationEndpointFilter extends OncePerRequestFilter {

  private final RequestMatcher requestMatcher;

  private final RedirectStrategy redirectStrategy = new DefaultRedirectStrategy();

  private AuthenticationFailureHandler authenticationFailureHandler =
      new JwtAuthenticationFailureHandler();

  private AuthenticationSuccessHandler authenticationSuccessHandler =
      this::sendAuthorizationResponse;

  private final LogoutHandler logoutHandler;

  private AuthenticationConverter authenticationConverter;

  private AuthenticationDetailsSource<HttpServletRequest, ?> authenticationDetailsSource =
      new WebAuthenticationDetailsSource();

  private final AuthenticationManager authenticationManager;

  public JwtLogoutAuthenticationEndpointFilter(
      RequestMatcher requestMatcher, AuthenticationManager authenticationManager) {
    Assert.notNull(requestMatcher, "requestMatcher cannot be empty");
    Assert.notNull(authenticationManager, "authenticationManager cannot be empty");
    this.authenticationManager = authenticationManager;
    this.logoutHandler = new SecurityContextLogoutHandler();
    this.requestMatcher = requestMatcher;
    authenticationConverter = new JwtLogoutAuthenticationConverter();
  }

  public void setAuthenticationFailureHandler(
      AuthenticationFailureHandler authenticationFailureHandler) {
    Assert.notNull(authenticationFailureHandler, "authenticationFailureHandler cannot be null");
    this.authenticationFailureHandler = authenticationFailureHandler;
  }

  public void setAuthenticationSuccessHandler(
      AuthenticationSuccessHandler authenticationSuccessHandler) {
    Assert.notNull(authenticationFailureHandler, "authenticationSuccessHandler cannot be null");
    this.authenticationSuccessHandler = authenticationSuccessHandler;
  }

  public void setAuthenticationConverter(AuthenticationConverter authenticationConverter) {
    Assert.notNull(authenticationConverter, "authenticationConverter cannot be null");
    this.authenticationConverter = authenticationConverter;
  }

  public void setAuthenticationDetailsSource(
      AuthenticationDetailsSource<HttpServletRequest, ?> authenticationDetailsSource) {
    Assert.notNull(authenticationDetailsSource, "authenticationDetailsSource cannot be null");
    this.authenticationDetailsSource = authenticationDetailsSource;
  }

  @Override
  protected void doFilterInternal(
      @NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain)
      throws ServletException, IOException {
    if (!requestMatcher.matches(request)) {
      filterChain.doFilter(request, response);
      return;
    }
    try {
      Authentication authentication = authenticationConverter.convert(request);
      if (authentication instanceof AbstractAuthenticationToken token) {
        Object details = this.authenticationDetailsSource.buildDetails(request);
        token.setDetails(details);
        if (details instanceof WebAuthenticationDetails webAuthenticationDetails) {
          webAuthenticationDetails.setAuthenticationProvider(AuthenticationProvider.JWT);
        }
      }
      Authentication authenticationResult = authenticationManager.authenticate(authentication);
      authenticationSuccessHandler.onAuthenticationSuccess(request, response, authenticationResult);
    } catch (JwtAuthenticationException ex) {
      if (this.logger.isTraceEnabled()) {
        this.logger.trace(
            Messages.get("log.protocol.jwt.logout_request_failed", ex.getError()), ex);
      }
      this.authenticationFailureHandler.onAuthenticationFailure(request, response, ex);
    } catch (Exception ex) {
      JwtError error = new JwtError(JwtErrorCodes.SERVER_ERROR, ex.getMessage(), JWT_ERROR_URI);
      if (this.logger.isTraceEnabled()) {
        this.logger.trace(error, ex);
      }
      this.authenticationFailureHandler.onAuthenticationFailure(
          request, response, new JwtAuthenticationException(error));
    }
  }

  private void sendAuthorizationResponse(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication)
      throws IOException {
    JwtLogoutAuthenticationToken jwtLogoutAuthentication =
        (JwtLogoutAuthenticationToken) authentication;

    if (jwtLogoutAuthentication.isPrincipalAuthenticated()
        && StringUtils.hasText(jwtLogoutAuthentication.getSessionId())) {

      this.logoutHandler.logout(
          request, response, (Authentication) jwtLogoutAuthentication.getPrincipal());
    }

    UriComponentsBuilder uriBuilder =
        UriComponentsBuilder.fromUriString(jwtLogoutAuthentication.getPostLogoutRedirectUri());

    String redirectUri = uriBuilder.build(true).toUriString();
    this.redirectStrategy.sendRedirect(request, response, redirectUri);
  }
}
