package cn.tolim.brainid.core.web.frontend;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.web.filter.OncePerRequestFilter;

public class FrontendCacheFilter extends OncePerRequestFilter {

  private static final Pattern HASHED_ASSET_PATH =
      Pattern.compile(".*\\.[0-9a-fA-F]{8}(?:\\.[a-z0-9]+)+$");

  private static final Set<String> NON_FRONTEND_PREFIXES =
      Set.of(
          "/apis/",
          "/oauth2/",
          "/login/oauth2/",
          "/connect/",
          "/userinfo",
          "/logout",
          "/actuator");

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    String method = request.getMethod();
    if (!"GET".equals(method) && !"HEAD".equals(method)) {
      return true;
    }
    String path = request.getRequestURI().substring(request.getContextPath().length());
    return NON_FRONTEND_PREFIXES.stream().anyMatch(path::startsWith);
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    String path = request.getRequestURI().substring(request.getContextPath().length());
    if (HASHED_ASSET_PATH.matcher(path).matches()) {
      response.setHeader(
          HttpHeaders.CACHE_CONTROL,
          CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable().getHeaderValue());
    } else {
      response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noCache().getHeaderValue());
    }
    filterChain.doFilter(request, response);
  }
}
