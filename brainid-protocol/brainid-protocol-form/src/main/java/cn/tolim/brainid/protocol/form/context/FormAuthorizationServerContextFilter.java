package cn.tolim.brainid.protocol.form.context;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.APP_CODE;

import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.application.core.context.ApplicationContext;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.application.core.exception.AppNotConfigException;
import cn.tolim.brainid.application.core.exception.AppNotExistException;
import cn.tolim.brainid.application.form.FormApplicationService;
import cn.tolim.brainid.application.form.model.FormProtocolConfig;
import cn.tolim.brainid.communal.exception.app.AppAccessDeniedException;
import cn.tolim.brainid.protocol.core.EndpointMatcher;
import cn.tolim.brainid.support.security.userdetails.Application;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.util.SecurityUtils;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.*;
import lombok.Getter;
import org.jspecify.annotations.NonNull;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.Assert;
import org.springframework.web.filter.OncePerRequestFilter;

public final class FormAuthorizationServerContextFilter extends OncePerRequestFilter {

  @Getter private final List<EndpointMatcher> endpointMatchers;

  private final ApplicationServiceLoader applicationServiceLoader;

  public FormAuthorizationServerContextFilter(
      List<EndpointMatcher> endpointMatchers, ApplicationServiceLoader applicationServiceLoader) {
    Assert.notNull(endpointMatchers, "endpointMatchers cannot be null");
    Assert.notNull(applicationServiceLoader, "applicationServiceLoader cannot be null");
    this.applicationServiceLoader = applicationServiceLoader;
    this.endpointMatchers = endpointMatchers;
  }

  @Override
  protected void doFilterInternal(
      @NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain)
      throws ServletException, IOException {
    boolean match = false, access = false;
    Map<String, String> variables = new HashMap<>(16);
    for (EndpointMatcher endpointMatcher : endpointMatchers) {
      RequestMatcher requestMatcher = endpointMatcher.getRequestMatcher();
      if (requestMatcher.matches(request)) {
        match = true;
        access = endpointMatcher.getAccess();
        variables = requestMatcher.matcher(request).getVariables();
      }
    }
    if (!match) {
      filterChain.doFilter(request, response);
      return;
    }
    String appCode = variables.get(APP_CODE);

    if (access && SecurityUtils.isAuthenticated()) {
      UserDetails userDetails = SecurityUtils.getCurrentUser();
      Collection<Application> applications = userDetails.getApplications();
      if (applications.stream().noneMatch(application -> application.getCode().equals(appCode))) {
        response.sendError(
            HttpServletResponse.SC_FORBIDDEN, new AppAccessDeniedException().getMessage());
        return;
      }
    }
    try {

      FormApplicationService applicationService =
          (FormApplicationService) applicationServiceLoader.getApplicationServiceByAppCode(appCode);
      FormProtocolConfig config = applicationService.getProtocolConfig(appCode);
      if (Objects.isNull(config)) {
        throw new AppNotExistException();
      }
      if (!config.getConfigured()) {
        throw new AppNotConfigException();
      }

      ApplicationContextHolder.setContext(new DefaultApplicationContext(config));
      filterChain.doFilter(request, response);

    } finally {
      ApplicationContextHolder.resetContext();
    }
  }

  private record DefaultApplicationContext(FormProtocolConfig config)
      implements ApplicationContext {

    private DefaultApplicationContext {
      Assert.notNull(config, "config cannot be null");
    }

    @Override
    public String getAppId() {
      return this.config.getAppId();
    }

    @Override
    public String getClientId() {
      return config.getClientId();
    }

    @Override
    public String getAppCode() {
      return config.getAppCode();
    }

    @Override
    public String getAppTemplate() {
      return config.getAppTemplate();
    }

    @Override
    public Map<String, Object> getConfig() {
      Map<String, Object> config = new HashMap<>(16);
      config.put(FormProtocolConfig.class.getName(), this.config);
      return config;
    }
  }
}
