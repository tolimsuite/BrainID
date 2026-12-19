package cn.tolim.brainid.protocol.cas.endpoint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import cn.tolim.brainid.application.cas.model.CasProtocolConfig;
import cn.tolim.brainid.application.core.context.ApplicationContext;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.protocol.cas.CasTicketService;
import cn.tolim.brainid.protocol.cas.InMemoryCasTicketService;
import cn.tolim.brainid.support.constant.BrainIdConstants;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.util.UriComponentsBuilder;

class CasLoginEndpointFilterTest {

  private static final String API =
      BrainIdConstants.API_PATH + "/authorize/cas/app-code";
  private static final String SERVICE = "https://app.example.com/cas";

  private final InMemoryCasTicketService ticketService = new InMemoryCasTicketService();
  private final CasProtocolConfig config = config();

  @BeforeEach
  void setUp() {
    ApplicationContextHolder.setContext(context());
  }

  @AfterEach
  void cleanup() {
    ApplicationContextHolder.resetContext();
    SecurityContextHolder.clearContext();
  }

  @Test
  void unauthenticatedRequestContinuesFilterChainWithoutIssuingTicket() throws Exception {
    CasTicketService mockTicketService = mock(CasTicketService.class);
    CasLoginEndpointFilter filter = filter(mockTicketService);
    MockHttpServletRequest request = new MockHttpServletRequest("GET", API + "/login");
    request.setParameter("service", SERVICE);
    AtomicBoolean chainCalled = new AtomicBoolean();
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, (req, res) -> chainCalled.set(true));

    assertThat(chainCalled).isTrue();
    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(response.getRedirectedUrl()).isNull();
    verifyNoInteractions(mockTicketService);
  }

  @Test
  void authenticatedRequestRedirectsWithIssuedServiceTicket() throws Exception {
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                user(), null, AuthorityUtils.NO_AUTHORITIES));
    MockHttpServletRequest request = new MockHttpServletRequest("GET", API + "/login");
    request.setParameter("service", SERVICE);
    AtomicBoolean chainCalled = new AtomicBoolean();
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter(ticketService).doFilter(request, response, (req, res) -> chainCalled.set(true));

    assertThat(chainCalled).isFalse();
    assertThat(response.getStatus()).isEqualTo(302);
    String redirect = response.getRedirectedUrl();
    assertThat(redirect).startsWith(SERVICE + "?ticket=ST-");
    String ticket =
        UriComponentsBuilder.fromUriString(redirect).build().getQueryParams().getFirst("ticket");
    assertThat(ticket).isNotNull();
    assertThat(ticketService.validate(config, SERVICE, ticket)).isNotNull();
  }

  @Test
  void authenticatedRequestWithUnknownServiceIsRejected() throws Exception {
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                user(), null, AuthorityUtils.NO_AUTHORITIES));
    MockHttpServletRequest request = new MockHttpServletRequest("GET", API + "/login");
    request.setParameter("service", "https://evil.example.com/cas");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter(ticketService).doFilter(request, response, (req, res) -> {});

    assertThat(response.getStatus()).isEqualTo(400);
  }

  private CasLoginEndpointFilter filter(CasTicketService service) {
    return new CasLoginEndpointFilter(
        PathPatternRequestMatcher.pathPattern(HttpMethod.GET, API + "/login"),
        service,
        mock(AuditEventPublish.class));
  }

  private CasProtocolConfig config() {
    return CasProtocolConfig.builder()
        .appId("app-id")
        .appName("App")
        .clientId("client-id")
        .clientSecret("client-secret")
        .appCode("app-code")
        .appTemplate("CAS")
        .serviceUrls(Set.of(SERVICE))
        .ticketTimeToLive(Duration.ofSeconds(60))
        .pgtTimeToLive(Duration.ofSeconds(28800))
        .configured(true)
        .build();
  }

  private ApplicationContext context() {
    return new ApplicationContext() {
      @Override
      public String getAppId() {
        return config.getAppId();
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
        return Map.of(CasProtocolConfig.class.getName(), config);
      }
    };
  }

  private UserDetails user() {
    return new UserDetails(
        "user-id",
        "alice",
        "",
        null,
        true,
        true,
        true,
        true,
        AuthorityUtils.NO_AUTHORITIES);
  }
}
