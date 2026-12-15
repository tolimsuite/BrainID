package cn.tolim.brainid.protocol.cas.endpoint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import cn.tolim.brainid.application.cas.model.CasProtocolConfig;
import cn.tolim.brainid.application.core.context.ApplicationContext;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.protocol.cas.CasProxyCallback;
import cn.tolim.brainid.protocol.cas.CasTicketService;
import cn.tolim.brainid.protocol.cas.InMemoryCasTicketService;
import cn.tolim.brainid.support.Version;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

class CasProxyFlowTest {

  private static final String API =
      "/apis/brainid.tolim.cn/" + Version.getVersion() + "/authorize/cas/app-code";
  private final InMemoryCasTicketService ticketService = new InMemoryCasTicketService();
  private final CasProtocolConfig config = config();

  @AfterEach
  void cleanup() {
    ApplicationContextHolder.resetContext();
  }

  @Test
  void issuesProxyTicketAndValidatesProxyChain() throws Exception {
    ApplicationContextHolder.setContext(context(config));
    String service = "https://app.example.com/cas";
    String ticket = ticketService.issue(config, user(), service);
    AtomicReference<String> pgtRef = new AtomicReference<>();
    AtomicReference<String> iouRef = new AtomicReference<>();
    CasProxyCallback callback =
        (url, pgtId, pgtIou) -> {
          pgtRef.set(pgtId);
          iouRef.set(pgtIou);
          return true;
        };
    CasServiceValidationEndpointFilter validationFilter = validationFilter(callback);
    MockHttpServletRequest validateRequest =
        new MockHttpServletRequest("GET", API + "/p3/serviceValidate");
    validateRequest.setParameter("service", service);
    validateRequest.setParameter("ticket", ticket);
    validateRequest.setParameter("pgtUrl", "https://app.example.com/pgt");
    MockHttpServletResponse validateResponse = new MockHttpServletResponse();

    validationFilter.doFilter(validateRequest, validateResponse, (req, res) -> {});

    assertThat(validateResponse.getContentAsString())
        .contains("<cas:proxyGrantingTicket>" + iouRef.get() + "</cas:proxyGrantingTicket>");
    assertThat(pgtRef.get()).startsWith("PGT-");

    String targetService = "https://target.example.com/app";
    CasProxyEndpointFilter proxyFilter =
        new CasProxyEndpointFilter(
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, API + "/proxy"),
            ticketService,
            targetService::equals);
    MockHttpServletRequest proxyRequest =
        new MockHttpServletRequest("GET", API + "/proxy");
    proxyRequest.setParameter("pgt", pgtRef.get());
    proxyRequest.setParameter("targetService", targetService);
    MockHttpServletResponse proxyResponse = new MockHttpServletResponse();

    proxyFilter.doFilter(proxyRequest, proxyResponse, (req, res) -> {});

    Matcher matcher = Pattern.compile("(PT-[A-Za-z0-9]+)").matcher(proxyResponse.getContentAsString());
    assertThat(matcher.find()).isTrue();
    String proxyTicket = matcher.group(1);

    CasServiceValidationEndpointFilter proxyValidateFilter = validationFilter(callback);
    MockHttpServletRequest proxyValidateRequest =
        new MockHttpServletRequest("GET", API + "/proxyValidate");
    proxyValidateRequest.setParameter("service", targetService);
    proxyValidateRequest.setParameter("ticket", proxyTicket);
    MockHttpServletResponse proxyValidateResponse = new MockHttpServletResponse();

    proxyValidateFilter.doFilter(proxyValidateRequest, proxyValidateResponse, (req, res) -> {});

    assertThat(proxyValidateResponse.getContentAsString())
        .contains("<cas:user>alice</cas:user>")
        .contains("<cas:proxies><cas:proxy>" + service + "</cas:proxy></cas:proxies>");
  }

  @Test
  void rejectsProxyCallbackOutsideServiceOrigin() throws Exception {
    ApplicationContextHolder.setContext(context(config));
    String ticket = ticketService.issue(config, user(), "https://app.example.com/cas");
    CasServiceValidationEndpointFilter filter = validationFilter((url, pgtId, iou) -> true);
    MockHttpServletRequest request =
        new MockHttpServletRequest("GET", API + "/serviceValidate");
    request.setParameter("service", "https://app.example.com/cas");
    request.setParameter("ticket", ticket);
    request.setParameter("pgtUrl", "https://evil.example.com/pgt");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, (req, res) -> {});

    assertThat(response.getContentAsString()).contains("authenticationFailure code=\"INVALID_REQUEST\"");
  }

  private CasServiceValidationEndpointFilter validationFilter(CasProxyCallback callback) {
    return new CasServiceValidationEndpointFilter(
        PathPatternRequestMatcher.pathPattern(HttpMethod.GET, API + "/**"),
        ticketService,
        callback);
  }

  private CasProtocolConfig config() {
    return CasProtocolConfig.builder()
        .appId("app-id")
        .appName("App")
        .clientId("client-id")
        .clientSecret("client-secret")
        .appCode("app-code")
        .appTemplate("CAS")
        .serviceUrls(Set.of("https://app.example.com/cas", "https://target.example.com/app"))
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
