package cn.tolim.brainid.core.security.filter;

import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.core.security.configurer.DefaultSecurityConfigurers;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.jspecify.annotations.NonNull;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.filter.OncePerRequestFilter;

@Order(Ordered.HIGHEST_PRECEDENCE)
public class ContentSecurityPolicyFilter extends OncePerRequestFilter {

  private final DefaultSecurityConfigurers securityConfigurers;

  public ContentSecurityPolicyFilter(SettingRepository settingRepository) {
    this.securityConfigurers = new DefaultSecurityConfigurers(settingRepository);
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    String path = request.getRequestURI().substring(request.getContextPath().length());
    if (path.startsWith("/apis/")
        || path.startsWith("/oauth2/")
        || path.startsWith("/login/oauth2/")
        || path.startsWith("/connect/")
        || path.startsWith("/userinfo")
        || path.startsWith("/logout/connect/back-channel/")
        || path.startsWith("/actuator/")) {
      return true;
    }
    String accept = request.getHeader("Accept");
    return accept == null || !accept.contains("text/html");
  }

  @Override
  protected void doFilterInternal(
      @NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain)
      throws ServletException, IOException {
    response.setHeader("Content-Security-Policy", securityConfigurers.resolveContentSecurityPolicy());
    filterChain.doFilter(request, response);
  }
}
