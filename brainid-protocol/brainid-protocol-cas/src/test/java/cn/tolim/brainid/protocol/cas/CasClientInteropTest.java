package cn.tolim.brainid.protocol.cas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import cn.tolim.brainid.application.cas.model.CasProtocolConfig;
import cn.tolim.brainid.application.core.context.ApplicationContext;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.protocol.cas.endpoint.CasServiceValidationEndpointFilter;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apereo.cas.client.validation.Assertion;
import org.apereo.cas.client.validation.Cas30ProxyTicketValidator;
import org.apereo.cas.client.validation.Cas30ServiceTicketValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

class CasClientInteropTest {

  private final InMemoryCasTicketService ticketService = new InMemoryCasTicketService();
  private final CasProtocolConfig config =
      CasProtocolConfig.builder()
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

  @AfterEach
  void cleanup() {
    ApplicationContextHolder.resetContext();
  }

  @Test
  void apereoCas30ClientValidatesServiceTicket() throws Exception {
    String ticket = ticketService.issue(config, user(), "https://app.example.com/cas");
    CasServiceValidationEndpointFilter filter =
        new CasServiceValidationEndpointFilter(
            request -> true, ticketService, mock(CasProxyCallback.class));
    HttpServer server = startServer(filter);
    try {
      Cas30ServiceTicketValidator validator =
          new Cas30ServiceTicketValidator("http://127.0.0.1:" + server.getAddress().getPort());
      Assertion assertion = validator.validate(ticket, "https://app.example.com/cas");
      assertThat(assertion.getPrincipal().getName()).isEqualTo("alice");
      assertThat(assertion.getPrincipal().getAttributes())
          .containsEntry("email", "alice@example.com");
    } finally {
      server.stop(0);
    }
  }

  @Test
  void apereoCas30ClientValidatesProxyTicket() throws Exception {
    String service = "https://app.example.com/cas";
    String ticket = ticketService.issue(config, user(), service);
    CasTicket source = ticketService.validate(config, service, ticket);
    String pgtId = ticketService.createProxyGrantingTicket(config, source, List.of());
    CasTicket pgt = ticketService.findProxyGrantingTicket(config, pgtId);
    String targetService = "https://target.example.com/app";
    String proxyTicket = ticketService.issueProxyTicket(config, pgt, targetService);
    CasServiceValidationEndpointFilter filter =
        new CasServiceValidationEndpointFilter(
            request -> true, ticketService, mock(CasProxyCallback.class));
    HttpServer server = startServer(filter);
    try {
      Cas30ProxyTicketValidator validator =
          new Cas30ProxyTicketValidator("http://127.0.0.1:" + server.getAddress().getPort());
      validator.setAcceptAnyProxy(true);
      Assertion assertion = validator.validate(proxyTicket, targetService);
      assertThat(assertion.getPrincipal().getName()).isEqualTo("alice");
    } finally {
      server.stop(0);
    }
  }

  private HttpServer startServer(CasServiceValidationEndpointFilter filter) throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/",
        exchange -> {
          try {
            URI uri = exchange.getRequestURI();
            MockHttpServletRequest request = new MockHttpServletRequest("GET", uri.getPath());
            request.setQueryString(uri.getRawQuery());
            if (uri.getRawQuery() != null) {
              for (String part : uri.getRawQuery().split("&")) {
                int index = part.indexOf('=');
                String key = URLDecoder.decode(part.substring(0, index), StandardCharsets.UTF_8);
                String value =
                    URLDecoder.decode(part.substring(index + 1), StandardCharsets.UTF_8);
                request.setParameter(key, value);
              }
            }
            MockHttpServletResponse response = new MockHttpServletResponse();
            ApplicationContextHolder.setContext(context());
            try {
              filter.doFilter(request, response, (req, res) -> {});
            } finally {
              ApplicationContextHolder.resetContext();
            }
            byte[] body = response.getContentAsByteArray();
            exchange.getResponseHeaders().add("Content-Type", response.getContentType());
            exchange.sendResponseHeaders(response.getStatus(), body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
          } catch (Exception e) {
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
          }
        });
    server.start();
    return server;
  }

  private ApplicationContext context() {
    CasProtocolConfig configValue = config;
    return new ApplicationContext() {
      @Override
      public String getAppId() {
        return configValue.getAppId();
      }

      @Override
      public String getClientId() {
        return configValue.getClientId();
      }

      @Override
      public String getAppCode() {
        return configValue.getAppCode();
      }

      @Override
      public String getAppTemplate() {
        return configValue.getAppTemplate();
      }

      @Override
      public Map<String, Object> getConfig() {
        return Map.of(CasProtocolConfig.class.getName(), configValue);
      }
    };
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
}
