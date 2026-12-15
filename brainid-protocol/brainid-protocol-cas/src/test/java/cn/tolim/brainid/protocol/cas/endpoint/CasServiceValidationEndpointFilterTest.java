package cn.tolim.brainid.protocol.cas.endpoint;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.application.cas.model.CasProtocolConfig;
import cn.tolim.brainid.application.core.context.ApplicationContext;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.protocol.cas.CasProxyCallback;
import cn.tolim.brainid.protocol.cas.InMemoryCasTicketService;
import static org.mockito.Mockito.mock;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.http.HttpMethod;

class CasServiceValidationEndpointFilterTest {

  private final InMemoryCasTicketService ticketService = new InMemoryCasTicketService();
  private final CasProtocolConfig config = config();

  @AfterEach
  void cleanup() {
    ApplicationContextHolder.resetContext();
  }

  @Test
  void returnsCas3AttributesAndConsumesTicket() throws Exception {
    ApplicationContextHolder.setContext(context(config));
    String ticket = ticketService.issue(config, user(), "https://app.example.com/cas");
    CasServiceValidationEndpointFilter filter = filter();
    MockHttpServletRequest request =
        new MockHttpServletRequest("GET", "/apis/brainid.tolim.cn/0.1.0-beta.2/authorize/cas/app-code/p3/serviceValidate");
    request.setParameter("service", "https://app.example.com/cas");
    request.setParameter("ticket", ticket);
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, (req, res) -> {});

    assertThat(response.getContentAsString())
        .contains("<cas:user>alice</cas:user>")
        .contains("<cas:email>alice@example.com</cas:email>")
        .doesNotContain("authenticationFailure");
    assertThat(ticketService.validate(config, "https://app.example.com/cas", ticket)).isNull();
  }

  @Test
  void rejectsUnknownService() throws Exception {
    ApplicationContextHolder.setContext(context(config));
    CasServiceValidationEndpointFilter filter = filter();
    MockHttpServletRequest request =
        new MockHttpServletRequest("GET", "/apis/brainid.tolim.cn/0.1.0-beta.2/authorize/cas/app-code/serviceValidate");
    request.setParameter("service", "https://evil.example.com/cas");
    request.setParameter("ticket", "ST-invalid");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, (req, res) -> {});

    assertThat(response.getContentAsString())
        .contains("authenticationFailure code=\"INVALID_SERVICE\"");
  }

  @Test
  void returnsCas1NoForInvalidTicket() throws Exception {
    ApplicationContextHolder.setContext(context(config));
    CasServiceValidationEndpointFilter filter = filter();
    MockHttpServletRequest request =
        new MockHttpServletRequest("GET", "/apis/brainid.tolim.cn/0.1.0-beta.2/authorize/cas/app-code/validate");
    request.setParameter("service", "https://app.example.com/cas");
    request.setParameter("ticket", "ST-invalid");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, (req, res) -> {});

    assertThat(response.getContentAsString()).isEqualTo("no\n\n");
  }

  private CasServiceValidationEndpointFilter filter() {
    return new CasServiceValidationEndpointFilter(
        PathPatternRequestMatcher.pathPattern(
            HttpMethod.GET, "/apis/brainid.tolim.cn/0.1.0-beta.2/authorize/cas/{appCode}/**"),
        ticketService,
        mock(CasProxyCallback.class));
  }

  private CasProtocolConfig config() {
    return CasProtocolConfig.builder()
        .appId("app-id")
        .appName("App")
        .clientId("client-id")
        .clientSecret("client-secret")
        .appCode("app-code")
        .appTemplate("CAS")
        .serviceUrls(Set.of("https://app.example.com/cas"))
        .ticketTimeToLive(Duration.ofSeconds(60))
        .pgtTimeToLive(Duration.ofSeconds(28800))
        .configured(true)
        .build();
  }

  private UserDetails user() {
    UserDetails user =
        new UserDetails(
            "user-id",
            "alice",
            "",
            null,
            true,
            true,
            true,
            true,
            AuthorityUtils.NO_AUTHORITIES);
    user.setEmail("alice@example.com");
    return user;
  }

  private ApplicationContext context(CasProtocolConfig casConfig) {
    return new ApplicationContext() {
      @Override
      public String getAppId() {
        return casConfig.getAppId();
      }

      @Override
      public String getClientId() {
        return casConfig.getClientId();
      }

      @Override
      public String getAppCode() {
        return casConfig.getAppCode();
      }

      @Override
      public String getAppTemplate() {
        return casConfig.getAppTemplate();
      }

      @Override
      public Map<String, Object> getConfig() {
        return Map.of(CasProtocolConfig.class.getName(), casConfig);
      }
    };
  }
}