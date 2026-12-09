package cn.tolim.brainid.protocol.form.context;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.application.form.FormApplicationService;
import cn.tolim.brainid.application.form.model.FormProtocolConfig;
import cn.tolim.brainid.protocol.core.EndpointMatcher;
import cn.tolim.brainid.support.security.userdetails.Application;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.RequestMatcher;

class FormAuthorizationServerContextFilterTest {

  private final ApplicationServiceLoader applicationServiceLoader =
      mock(ApplicationServiceLoader.class);

  @AfterEach
  void clearContext() {
    ApplicationContextHolder.resetContext();
    SecurityContextHolder.clearContext();
  }

  @Test
  void rejectsApplicationNotGrantedToUser() throws Exception {
    MockHttpServletRequest request = request();
    FormAuthorizationServerContextFilter filter = filter(request);
    MockHttpServletResponse response = new MockHttpServletResponse();
    authenticateWith(List.of());

    filter.doFilter(request, response, (req, res) -> {});

    assertThat(response.getStatus()).isEqualTo(403);
  }

  @Test
  void allowsGrantedApplicationAndClearsContext() throws Exception {
    MockHttpServletRequest request = request();
    FormAuthorizationServerContextFilter filter = filter(request);
    MockHttpServletResponse response = new MockHttpServletResponse();
    AtomicBoolean invoked = new AtomicBoolean();
    authenticateWith(List.of(new Application("app-id", "app-code", "App", List.of())));
    FormApplicationService applicationService = mock(FormApplicationService.class);
    when(applicationService.getProtocolConfig("app-code")).thenReturn(config());
    when(applicationServiceLoader.getApplicationServiceByAppCode("app-code"))
        .thenReturn(applicationService);

    filter.doFilter(
        request,
        response,
        (req, res) -> {
          invoked.set(true);
          assertThat(ApplicationContextHolder.getApplicationContext()).isNotNull();
        });

    assertThat(invoked).isTrue();
    assertThat(ApplicationContextHolder.getApplicationContext()).isNull();
  }

  private FormAuthorizationServerContextFilter filter(MockHttpServletRequest request) {
    RequestMatcher requestMatcher = mock(RequestMatcher.class);
    RequestMatcher.MatchResult matchResult = mock(RequestMatcher.MatchResult.class);
    when(requestMatcher.matches(request)).thenReturn(true);
    when(requestMatcher.matcher(request)).thenReturn(matchResult);
    when(matchResult.getVariables()).thenReturn(Map.of("appCode", "app-code"));
    EndpointMatcher endpointMatcher = new EndpointMatcher(requestMatcher, true);
    return new FormAuthorizationServerContextFilter(
        List.of(endpointMatcher), applicationServiceLoader);
  }

  private MockHttpServletRequest request() {
    return new MockHttpServletRequest(
        "GET", "/apis/brainid.tolim.cn/v1/authorize/form/app-code/sso");
  }

  private void authenticateWith(List<Application> applications) {
    UserDetails user = mock(UserDetails.class);
    when(user.getApplications()).thenReturn(applications);
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
  }

  private FormProtocolConfig config() {
    return FormProtocolConfig.builder()
        .appId("app-id")
        .appName("App")
        .clientId("client-id")
        .clientSecret("client-secret")
        .appCode("app-code")
        .appTemplate("form")
        .configured(true)
        .build();
  }
}
