package cn.tolim.brainid.protocol.cas.endpoint;

import static cn.tolim.brainid.protocol.cas.constant.CasProtocolConstants.PGT_URL;
import static cn.tolim.brainid.protocol.cas.constant.CasProtocolConstants.PROXY_GRANTING_TICKET_IOU_PREFIX;
import static cn.tolim.brainid.protocol.cas.constant.CasProtocolConstants.SERVICE;
import static cn.tolim.brainid.protocol.cas.constant.CasProtocolConstants.TICKET;

import cn.tolim.brainid.application.cas.model.CasProtocolConfig;
import cn.tolim.brainid.protocol.cas.CasProxyCallback;
import cn.tolim.brainid.protocol.cas.CasTicket;
import cn.tolim.brainid.protocol.cas.CasTicketService;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.lang3.RandomStringUtils;
import org.jspecify.annotations.NonNull;
import org.springframework.http.MediaType;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.HtmlUtils;

public final class CasServiceValidationEndpointFilter extends OncePerRequestFilter {

  private final RequestMatcher requestMatcher;
  private final CasTicketService ticketService;
  private final CasProxyCallback proxyCallback;

  public CasServiceValidationEndpointFilter(
      RequestMatcher requestMatcher,
      CasTicketService ticketService,
      CasProxyCallback proxyCallback) {
    Assert.notNull(requestMatcher, "requestMatcher must not be null");
    Assert.notNull(ticketService, "ticketService must not be null");
    Assert.notNull(proxyCallback, "proxyCallback must not be null");
    this.requestMatcher = requestMatcher;
    this.ticketService = ticketService;
    this.proxyCallback = proxyCallback;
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
    String uri = request.getRequestURI();
    boolean v1 = uri.endsWith("/validate");
    boolean proxyValidate = uri.endsWith("/proxyValidate");
    boolean p3 = uri.endsWith("/p3/serviceValidate") || uri.endsWith("/p3/proxyValidate");
    CasProtocolConfig config = CasEndpointSupport.currentConfig();
    String service = request.getParameter(SERVICE);
    String ticket = request.getParameter(TICKET);
    if (service == null || service.isBlank() || ticket == null || ticket.isBlank()) {
      writeError(response, v1, "INVALID_REQUEST", "error.protocol.cas.invalid_request");
      return;
    }
    boolean serviceValid =
        CasEndpointSupport.isAllowedService(config, service)
            || (proxyValidate && CasEndpointSupport.isValidTargetService(service));
    if (!serviceValid) {
      writeError(response, v1, "INVALID_SERVICE", "error.protocol.cas.invalid_service");
      return;
    }
    CasTicket authorization = this.ticketService.validate(config, service, ticket);
    if (authorization == null) {
      writeError(response, v1, "INVALID_TICKET", "error.protocol.cas.invalid_ticket");
      return;
    }
    String ticketType =
        authorization.getTicketType() == null ? "ST" : authorization.getTicketType();
    if (v1 || (!proxyValidate && !"ST".equals(ticketType))) {
      writeError(response, v1, "INVALID_TICKET", "error.protocol.cas.invalid_ticket");
      return;
    }
    String pgtIou = null;
    if (!v1 && StringUtils.hasText(request.getParameter(PGT_URL))) {
      String pgtUrl = request.getParameter(PGT_URL);
      if (!CasEndpointSupport.isAllowedProxyCallback(pgtUrl, service)) {
        writeError(response, false, "INVALID_REQUEST", "error.protocol.cas.invalid_pgt_url");
        return;
      }
      String pgtId =
          this.ticketService.createProxyGrantingTicket(
              config, authorization, authorization.getProxies());
      String iou =
          PROXY_GRANTING_TICKET_IOU_PREFIX + RandomStringUtils.secure().nextAlphanumeric(48);
      if (!this.proxyCallback.validate(pgtUrl, pgtId, iou)) {
        this.ticketService.deleteProxyGrantingTicket(config, pgtId);
        writeError(
            response, false, "INVALID_TICKET", "error.protocol.cas.proxy_callback_failed");
        return;
      }
      pgtIou = iou;
    }
    if (v1) {
      writeV1Success(response, authorization.getUsername());
      return;
    }
    writeXmlSuccess(response, authorization, p3, pgtIou);
  }

  private void writeError(
      HttpServletResponse response, boolean v1, String code, String messageKey)
      throws IOException {
    String message = Messages.get(messageKey);
    if (v1) {
      response.setCharacterEncoding(StandardCharsets.UTF_8.name());
      response.setContentType(MediaType.TEXT_PLAIN_VALUE);
      response.getWriter().write("no\n\n");
      return;
    }
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.setContentType(MediaType.APPLICATION_XML_VALUE);
    String xml =
        "<cas:serviceResponse xmlns:cas=\"http://www.yale.edu/tp/cas\">"
            + "<cas:authenticationFailure code=\""
            + escape(code)
            + "\">"
            + escape(message)
            + "</cas:authenticationFailure></cas:serviceResponse>";
    response.getWriter().write(xml);
  }

  private void writeV1Success(HttpServletResponse response, String username) throws IOException {
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.setContentType(MediaType.TEXT_PLAIN_VALUE);
    response.getWriter().write("yes\n" + username + "\n");
  }

  private void writeXmlSuccess(
      HttpServletResponse response,
      CasTicket ticket,
      boolean includeAttributes,
      String pgtIou)
      throws IOException {
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.setContentType(MediaType.APPLICATION_XML_VALUE);
    StringBuilder xml = new StringBuilder();
    xml.append("<cas:serviceResponse xmlns:cas=\"http://www.yale.edu/tp/cas\">");
    xml.append("<cas:authenticationSuccess><cas:user>");
    xml.append(escape(ticket.getUsername()));
    xml.append("</cas:user>");
    if (includeAttributes) {
      Map<String, String> attributes = new LinkedHashMap<>();
      putIfPresent(attributes, "userId", ticket.getUserId());
      putIfPresent(attributes, "username", ticket.getUsername());
      putIfPresent(attributes, "email", ticket.getEmail());
      putIfPresent(attributes, "phone", ticket.getPhone());
      putIfPresent(attributes, "displayName", ticket.getFullName());
      putIfPresent(attributes, "nickName", ticket.getNickName());
      if (!attributes.isEmpty()) {
        xml.append("<cas:attributes>");
        for (Map.Entry<String, String> entry : attributes.entrySet()) {
          xml.append("<cas:")
              .append(entry.getKey())
              .append(">")
              .append(escape(entry.getValue()))
              .append("</cas:")
              .append(entry.getKey())
              .append(">");
        }
        xml.append("</cas:attributes>");
      }
    }
    if (StringUtils.hasText(pgtIou)) {
      xml.append("<cas:proxyGrantingTicket>").append(escape(pgtIou)).append("</cas:proxyGrantingTicket>");
    }
    List<String> proxies = ticket.getProxies();
    if (!proxies.isEmpty()) {
      xml.append("<cas:proxies>");
      for (String proxy : proxies) {
        xml.append("<cas:proxy>").append(escape(proxy)).append("</cas:proxy>");
      }
      xml.append("</cas:proxies>");
    }
    xml.append("</cas:authenticationSuccess></cas:serviceResponse>");
    response.getWriter().write(xml.toString());
  }

  private void putIfPresent(Map<String, String> attributes, String name, String value) {
    if (value != null && !value.isBlank()) {
      attributes.put(name, value);
    }
  }

  private String escape(String value) {
    return HtmlUtils.htmlEscape(value, StandardCharsets.UTF_8.name());
  }
}
