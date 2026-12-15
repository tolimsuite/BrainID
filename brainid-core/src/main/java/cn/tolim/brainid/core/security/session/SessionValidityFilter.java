package cn.tolim.brainid.core.security.session;

import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.DEFAULT_SECURITY_FILTER_CHAIN;

import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.core.security.configurer.DefaultSecurityConfigurers;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.jspecify.annotations.NonNull;
import org.springframework.cloud.context.scope.refresh.RefreshScopeRefreshedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class SessionValidityFilter extends OncePerRequestFilter
    implements ApplicationListener<RefreshScopeRefreshedEvent> {

  private final SettingRepository settingRepository;

  private volatile int sessionValidTimeSeconds;

  public SessionValidityFilter(SettingRepository settingRepository) {
    this.settingRepository = settingRepository;
    this.sessionValidTimeSeconds =
        DefaultSecurityConfigurers.resolveSessionValidTime(settingRepository);
  }

  @Override
  protected void doFilterInternal(
      @NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain)
      throws ServletException, IOException {
    HttpSession session = request.getSession(false);
    if (session != null && session.getMaxInactiveInterval() != sessionValidTimeSeconds) {
      session.setMaxInactiveInterval(sessionValidTimeSeconds);
    }
    filterChain.doFilter(request, response);
  }

  @Override
  public void onApplicationEvent(@NonNull RefreshScopeRefreshedEvent event) {
    if (event.getName() == null || DEFAULT_SECURITY_FILTER_CHAIN.equals(event.getName())) {
      this.sessionValidTimeSeconds =
          DefaultSecurityConfigurers.resolveSessionValidTime(settingRepository);
    }
  }
}
