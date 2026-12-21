package cn.tolim.brainid.auth.authentication;

import cn.tolim.brainid.core.security.cookie.BrainIdCookieWriter;
import cn.tolim.brainid.support.constant.BrainIdConstants;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Clears the remember-me cookie when the OIDC end-session endpoint logs out. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RememberMeLogoutCookieFilter extends OncePerRequestFilter {

  private final String cookieDomain;

  public RememberMeLogoutCookieFilter(
      @Value("${server.servlet.session.cookie.domain:}") String cookieDomain) {
    this.cookieDomain = cookieDomain;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !request.getRequestURI().endsWith("/connect/logout");
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    BrainIdCookieWriter.write(
        response,
        BrainIdConstants.REMEMBER_ME_COOKIE_NAME,
        "",
        this.cookieDomain,
        Duration.ZERO,
        true,
        "Lax");
    filterChain.doFilter(request, response);
  }
}
