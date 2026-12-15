package cn.tolim.brainid.protocol.cas.endpoint;

import static cn.tolim.brainid.protocol.cas.constant.CasProtocolConstants.SERVICE;
import static cn.tolim.brainid.protocol.cas.constant.CasProtocolConstants.TICKET;
import static cn.tolim.brainid.audit.event.type.EventType.APP_SSO;

import cn.tolim.brainid.application.cas.model.CasProtocolConfig;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.protocol.cas.CasTicketService;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.jspecify.annotations.NonNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.Assert;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UriComponentsBuilder;

public final class CasLoginEndpointFilter extends OncePerRequestFilter {

  private final RequestMatcher requestMatcher;
  private final CasTicketService ticketService;
  private final AuditEventPublish auditEventPublish;

  public CasLoginEndpointFilter(
      RequestMatcher requestMatcher,
      CasTicketService ticketService,
      AuditEventPublish auditEventPublish) {
    Assert.notNull(requestMatcher, "requestMatcher must not be null");
    Assert.notNull(ticketService, "ticketService must not be null");
    Assert.notNull(auditEventPublish, "auditEventPublish must not be null");
    this.requestMatcher = requestMatcher;
    this.ticketService = ticketService;
    this.auditEventPublish = auditEventPublish;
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
    String service = request.getParameter(SERVICE);
    if (!CasEndpointSupport.isAllowedService(config, service)) {
      response.sendError(
          HttpStatus.BAD_REQUEST.value(), Messages.get("error.protocol.cas.invalid_service"));
      return;
    }
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null || !(authentication.getPrincipal() instanceof UserDetails user)) {
      response.sendError(
          HttpStatus.UNAUTHORIZED.value(), Messages.get("error.protocol.cas.unauthorized"));
      return;
    }
    String ticket = this.ticketService.issue(config, user, service);
    this.auditEventPublish.publish(
        APP_SSO,
        authentication,
        EventStatus.SUCCESS,
        List.of(
            Target.builder()
                .id(config.getAppId())
                .type(TargetType.APPLICATION)
                .name(config.getAppName())
                .build()));
    String redirectUri =
        UriComponentsBuilder.fromUriString(service)
            .queryParam(TICKET, ticket)
            .build()
            .encode()
            .toUriString();
    response.sendRedirect(redirectUri);
  }

}
