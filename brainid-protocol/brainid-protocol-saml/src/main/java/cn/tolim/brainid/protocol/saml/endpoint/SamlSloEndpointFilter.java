package cn.tolim.brainid.protocol.saml.endpoint;

import static cn.tolim.brainid.audit.event.type.EventType.APP_SLO;

import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.communal.enums.app.SamlNameIdValueType;
import cn.tolim.brainid.core.context.ContextService;
import cn.tolim.brainid.protocol.saml.SamlLogoutMessageDecoder;
import cn.tolim.brainid.protocol.saml.SamlLogoutMessageGenerator;
import cn.tolim.brainid.protocol.saml.SamlLogoutRequest;
import cn.tolim.brainid.protocol.saml.SamlLogoutResponse;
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
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

public final class SamlSloEndpointFilter extends OncePerRequestFilter {

  private static final Logger logger = LoggerFactory.getLogger(SamlSloEndpointFilter.class);

  private final RequestMatcher requestMatcher;
  private final SamlLogoutMessageDecoder decoder;
  private final SamlLogoutMessageGenerator generator;
  private final AuditEventPublish auditEventPublish;
  private final LogoutHandler logoutHandler = new SecurityContextLogoutHandler();

  public SamlSloEndpointFilter(
      RequestMatcher requestMatcher,
      SamlLogoutMessageDecoder decoder,
      SamlLogoutMessageGenerator generator,
      AuditEventPublish auditEventPublish) {
    Assert.notNull(requestMatcher, "requestMatcher must not be null");
    Assert.notNull(decoder, "decoder must not be null");
    Assert.notNull(generator, "generator must not be null");
    Assert.notNull(auditEventPublish, "auditEventPublish must not be null");
    this.requestMatcher = requestMatcher;
    this.decoder = decoder;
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
    try {
      if (StringUtils.hasText(request.getParameter("SAMLResponse"))) {
        SamlLogoutResponse logoutResponse =
            this.decoder.decodeLogoutResponse(request, config);
        logger.info(
            Messages.get("log.protocol.saml.logout_response_received", logoutResponse.issuer()));
        response.sendRedirect(ContextService.getPortalLoginUrl());
        return;
      }
      if (!StringUtils.hasText(request.getParameter("SAMLRequest"))) {
        response.sendError(
            HttpServletResponse.SC_BAD_REQUEST, Messages.get("error.protocol.saml.invalid_request"));
        return;
      }
      SamlLogoutRequest logoutRequest = this.decoder.decodeLogoutRequest(request, config);
      String responseXml = this.generator.generateLogoutResponse(config, logoutRequest.id());
      String redirectUrl =
          SamlRedirectBinding.encodeSignedRedirect(
              config.getSloUrl(),
              "SAMLResponse",
              responseXml,
              logoutRequest.relayState(),
              SamlSigningCredentials.create(config));
      if (authentication != null
          && authentication.isAuthenticated()
          && authentication.getPrincipal() instanceof UserDetails user) {
        if (!matchesCurrentUser(config, user, logoutRequest.nameId())) {
          throw new SamlAuthenticationException(
              "INVALID_NAME_ID", Messages.get("error.protocol.saml.invalid_request"));
        }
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
      }
      response.sendRedirect(redirectUrl);
    } catch (SamlAuthenticationException ex) {
      logger.info(
          Messages.get("log.protocol.saml.logout_request_failed", ex.getCode(), ex.getMessage()));
      response.sendError(HttpServletResponse.SC_BAD_REQUEST, ex.getMessage());
    }
  }

  private boolean matchesCurrentUser(
      SamlProtocolConfig config, UserDetails user, String nameId) {
    SamlNameIdValueType valueType =
        config.getNameIdValueType() == null
            ? SamlNameIdValueType.USERNAME
            : config.getNameIdValueType();
    String expected =
        switch (valueType) {
          case USERNAME -> user.getUsername();
          case EMAIL -> user.getEmail();
          case USER_ID -> user.getId();
        };
    return StringUtils.hasText(expected) && expected.equals(nameId);
  }
}
