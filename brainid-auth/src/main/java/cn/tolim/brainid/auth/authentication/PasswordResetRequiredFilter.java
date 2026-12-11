package cn.tolim.brainid.auth.authentication;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.OidcEndpointConstants.AUTHORIZATION_ENDPOINT;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;

import cn.tolim.brainid.support.security.userdetails.UserDetails;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

public class PasswordResetRequiredFilter extends OncePerRequestFilter {

  private static final String INTERNAL_AUTHORIZE_PATH = "/oauth2/authorize";

  private static final RequestMatcher AUTHORIZE_REQUESTS =
      new OrRequestMatcher(
          PathPatternRequestMatcher.pathPattern(GET, INTERNAL_AUTHORIZE_PATH),
          PathPatternRequestMatcher.pathPattern(POST, INTERNAL_AUTHORIZE_PATH),
          PathPatternRequestMatcher.pathPattern(GET, AUTHORIZATION_ENDPOINT),
          PathPatternRequestMatcher.pathPattern(POST, AUTHORIZATION_ENDPOINT));

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !AUTHORIZE_REQUESTS.matches(request);
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null
        && authentication.getPrincipal() instanceof UserDetails userDetails
        && Boolean.TRUE.equals(userDetails.getNeedChangePassword())) {
      requestCache.saveRequest(request, response);
      response.sendRedirect("/reset-password");
      return;
    }
    filterChain.doFilter(request, response);
  }

  private final RequestCache requestCache = new HttpSessionRequestCache();
}
