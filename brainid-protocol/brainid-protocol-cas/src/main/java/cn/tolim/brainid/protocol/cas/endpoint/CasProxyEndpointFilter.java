package cn.tolim.brainid.protocol.cas.endpoint;

import static cn.tolim.brainid.protocol.cas.constant.CasProtocolConstants.PROXY_GRANTING_TICKET;
import static cn.tolim.brainid.protocol.cas.constant.CasProtocolConstants.TARGET_SERVICE;

import cn.tolim.brainid.application.cas.model.CasProtocolConfig;
import cn.tolim.brainid.protocol.cas.CasTicket;
import cn.tolim.brainid.protocol.cas.CasTicketService;
import cn.tolim.brainid.protocol.cas.CasServiceRegistry;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.jspecify.annotations.NonNull;
import org.springframework.http.MediaType;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.HtmlUtils;

public final class CasProxyEndpointFilter extends OncePerRequestFilter {

  private final RequestMatcher requestMatcher;
  private final CasTicketService ticketService;
  private final CasServiceRegistry serviceRegistry;

  public CasProxyEndpointFilter(
      RequestMatcher requestMatcher,
      CasTicketService ticketService,
      CasServiceRegistry serviceRegistry) {
    Assert.notNull(requestMatcher, "requestMatcher must not be null");
    Assert.notNull(ticketService, "ticketService must not be null");
    Assert.notNull(serviceRegistry, "serviceRegistry must not be null");
    this.requestMatcher = requestMatcher;
    this.ticketService = ticketService;
    this.serviceRegistry = serviceRegistry;
  }

  @Override
  protected void doFilterInternal(
      @NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain)
      throws ServletException, IOException {
    if (!this.requestMatcher.matches(request)) {
      filterChain.doFilter(request, response);
      return;
    }
    CasProtocolConfig config = CasEndpointSupport.currentConfig();
    String pgtId = request.getParameter(PROXY_GRANTING_TICKET);
    String targetService = request.getParameter(TARGET_SERVICE);
    if (!StringUtils.hasText(pgtId) || !StringUtils.hasText(targetService)) {
      writeFailure(response, "INVALID_REQUEST", Messages.get("error.protocol.cas.invalid_request"));
      return;
    }
    if (!CasEndpointSupport.isValidTargetService(targetService)
        || !this.serviceRegistry.isRegisteredService(targetService)) {
      writeFailure(
          response, "INVALID_SERVICE", Messages.get("error.protocol.cas.invalid_service"));
      return;
    }
    CasTicket pgt = this.ticketService.findProxyGrantingTicket(config, pgtId);
    if (pgt == null) {
      writeFailure(response, "INVALID_TICKET", Messages.get("error.protocol.cas.invalid_ticket"));
      return;
    }
    String proxyTicket = this.ticketService.issueProxyTicket(config, pgt, targetService);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.setContentType(MediaType.APPLICATION_XML_VALUE);
    response
        .getWriter()
        .write(
            "<cas:serviceResponse xmlns:cas=\"http://www.yale.edu/tp/cas\">"
                + "<cas:proxySuccess><cas:proxyTicket>"
                + escape(proxyTicket)
                + "</cas:proxyTicket></cas:proxySuccess></cas:serviceResponse>");
  }

  private void writeFailure(HttpServletResponse response, String code, String message)
      throws IOException {
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.setContentType(MediaType.APPLICATION_XML_VALUE);
    response
        .getWriter()
        .write(
            "<cas:serviceResponse xmlns:cas=\"http://www.yale.edu/tp/cas\">"
                + "<cas:proxyFailure code=\""
                + escape(code)
                + "\">"
                + escape(message)
                + "</cas:proxyFailure></cas:serviceResponse>");
  }

  private String escape(String value) {
    return HtmlUtils.htmlEscape(value, StandardCharsets.UTF_8.name());
  }
}
