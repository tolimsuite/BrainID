package cn.tolim.brainid.protocol.saml.endpoint;

import static cn.tolim.brainid.audit.event.type.EventType.APP_SLO;

import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.protocol.saml.SamlLogoutMessageGenerator;
import cn.tolim.brainid.protocol.saml.SamlRedirectBinding;
import cn.tolim.brainid.protocol.saml.SamlSigningCredentials;
import cn.tolim.brainid.protocol.saml.exception.SamlAuthenticationException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.Assert;
import org.springframework.web.filter.OncePerRequestFilter;

public final class SamlSloInitEndpointFilter extends OncePerRequestFilter {

  private static final Logger logger = LoggerFactory.getLogger(SamlSloInitEndpointFilter.class);

  private final RequestMatcher requestMatcher;
  private final SamlLogoutMessageGenerator generator;
  private final AuditEventPublish auditEventPublish;
  private final LogoutHandler logoutHandler = new SecurityContextLogoutHandler();

  public SamlSloInitEndpointFilter(
      RequestMatcher requestMatcher,
      SamlLogoutMessageGenerator generator,
      AuditEventPublish auditEventPublish) {
    Assert.notNull(requestMatcher, "requestMatcher must not be null");
    Assert.notNull(generator, "generator must not be null");
    Assert.notNull(auditEventPublish, "auditEventPublish must not be null");
    this.requestMatcher = requestMatcher;
    this.generator = generator;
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
    SamlProtocolConfig config = SamlEndpointSupport.currentConfig();
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null || !(authentication.getPrincipal() instanceof UserDetails user)) {
      response.sendError(
          HttpServletResponse.SC_UNAUTHORIZED, Messages.get("error.protocol.saml.unauthorized"));
      return;
    }
    try {
      String requestXml = this.generator.generateLogoutRequest(config, user);
      String redirectUrl =
          SamlRedirectBinding.encodeSignedRedirect(
              config.getSloUrl(),
              "SAMLRequest",
              requestXml,
              null,
              SamlSigningCredentials.create(config));
      this.auditEventPublish.publish(
          APP_SLO,
          authentication,
          EventStatus.SUCCESS,
          List.of(
              Target.builder()
                  .id(config.getAppId())
                  .type(TargetType.APPLICATION)
                  .name(config.getAppName())
                  .build()));
      this.logoutHandler.logout(request, response, authentication);
      response.sendRedirect(redirectUrl);
    } catch (SamlAuthenticationException ex) {
      logger.info(
          Messages.get("log.protocol.saml.logout_request_failed", ex.getCode(), ex.getMessage()));
      response.sendError(HttpServletResponse.SC_BAD_REQUEST, ex.getMessage());
    }
  }
}
