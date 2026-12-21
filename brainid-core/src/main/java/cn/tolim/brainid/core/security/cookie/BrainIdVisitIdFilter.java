package cn.tolim.brainid.core.security.cookie;

import cn.tolim.brainid.support.constant.BrainIdConstants;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class BrainIdVisitIdFilter extends OncePerRequestFilter {

  private static final Duration VALIDITY = Duration.ofDays(180);

  private final String cookieDomain;

  public BrainIdVisitIdFilter(@Value("${server.servlet.session.cookie.domain:}") String cookieDomain) {
    this.cookieDomain = cookieDomain;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    if (!BrainIdCookieWriter.hasCookie(request, BrainIdConstants.VISIT_ID_COOKIE_NAME)) {
      BrainIdCookieWriter.write(
          response,
          BrainIdConstants.VISIT_ID_COOKIE_NAME,
          UUID.randomUUID().toString(),
          this.cookieDomain,
          VALIDITY,
          true,
          "Lax");
    }
    filterChain.doFilter(request, response);
  }
}
