package cn.tolim.brainid.openapi.authorization;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class AccessTokenAuthenticationFilter extends OncePerRequestFilter {
  private final Logger logger = LoggerFactory.getLogger(AccessTokenAuthenticationFilter.class);
  private final AuthenticationManager authenticationManager;

  public AccessTokenAuthenticationFilter(AuthenticationManager authenticationManager) {
    this.authenticationManager = authenticationManager;
  }

  @Override
  protected void doFilterInternal(
      @NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain)
      throws ServletException, IOException {
    String token = resolveFromAuthorizationHeader(request);
    if (!StringUtils.isBlank(token)) {
      try {
        Authentication authentication =
            authenticationManager.authenticate(new AccessTokenAuthenticationToken(token));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
      } catch (InvalidBearerTokenException ignored) {
      }
    }
    filterChain.doFilter(request, response);
  }

  public static final String ACCESS_TOKEN_HEADER = "x-brainid-access-token";

  private String resolveFromAuthorizationHeader(HttpServletRequest request) {
    return request.getHeader(ACCESS_TOKEN_HEADER);
  }
}
