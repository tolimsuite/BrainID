package cn.tolim.brainid.portal.authentication;

import static cn.tolim.brainid.audit.event.type.EventType.LOGIN_PORTAL;
import static cn.tolim.brainid.authentication.core.constant.AuthenticationConstants.BIND_REDIRECT;
import static cn.tolim.brainid.core.context.ContextService.getPortalPublicBaseUrl;
import static cn.tolim.brainid.portal.constant.PortalConstants.JUMP_PATH;
import static cn.tolim.brainid.portal.constant.PortalConstants.REDIRECT_URI;
import static cn.tolim.brainid.portal.constant.PortalConstants.SAVED_REDIRECT;
import static cn.tolim.brainid.support.constant.BrainIdConstants.CAPTCHA_CODE_SESSION;
import static cn.tolim.brainid.support.context.ServletContextService.isHtmlRequest;
import static cn.tolim.brainid.support.security.authentication.AuthenticationProvider.USERNAME_PASSWORD;

import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderAuthentication;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderNotBindAuthentication;
import cn.tolim.brainid.authentication.core.authentication.OtpAuthentication;
import cn.tolim.brainid.authentication.core.template.BindIdentityProviderTemplate;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.support.enums.SecretType;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.security.authentication.AuthenticationProvider;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.util.HttpResponseUtils;
import cn.tolim.brainid.support.util.HttpUrlUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.WebAttributes;
import org.springframework.security.web.authentication.AbstractAuthenticationTargetUrlRequestHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

public class PortalAuthenticationSuccessHandler
    extends AbstractAuthenticationTargetUrlRequestHandler
    implements org.springframework.security.web.authentication.AuthenticationSuccessHandler {

  private final Logger logger = LoggerFactory.getLogger(PortalAuthenticationSuccessHandler.class);

  private static final String REQUIRE_USER_BIND = "require_user_bind";

  @Override
  public void onAuthenticationSuccess(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication)
      throws IOException {
    boolean isHtmlRequest = isHtmlRequest(request);
    clearAuthenticationAttributes(request);
    if (response.isCommitted()) {
      return;
    }
    HttpSession session = request.getSession(false);
    if (authentication instanceof IdentityProviderNotBindAuthentication) {
      if (!isHtmlRequest) {
        HttpResponseUtils.flushResponseJson(
            response,
            HttpStatus.BAD_REQUEST.value(),
            ApiRestResult.builder().status(REQUIRE_USER_BIND).message(REQUIRE_USER_BIND).build());
        return;
      }
      bindIdentityProviderTemplate.sendAuthorizationResponse(response, ApiRestResult.ok());
      return;
    }
    fillPrincipal(authentication, request, response);
    updateAuthSuccessCount(authentication);
    UserDetails principal = (UserDetails) authentication.getPrincipal();
    List<Target> targets =
        List.of(
            Target.builder()
                .type(TargetType.PORTAL)
                .id(principal.getId())
                .name(principal.getUsername())
                .build());
    auditEventPublish.publish(LOGIN_PORTAL, authentication, EventStatus.SUCCESS, targets);
    if (isHtmlRequest) {
      if (session != null && Boolean.TRUE.equals(session.getAttribute(BIND_REDIRECT))) {
        session.removeAttribute(BIND_REDIRECT);
        bindIdentityProviderTemplate.sendAuthorizationResponse(response, ApiRestResult.ok());
      } else {
        saveRedirectUri(request);
        response.sendRedirect(HttpUrlUtils.format(getPortalPublicBaseUrl() + JUMP_PATH));
      }
      return;
    }
    saveRedirectUri(request);
    HttpResponseUtils.flushResponseJson(response, HttpStatus.OK.value(), ApiRestResult.ok());
  }

  static void saveRedirectUri(HttpServletRequest request) {
    String redirectUri = request.getParameter(REDIRECT_URI);
    if (StringUtils.isBlank(redirectUri)) {
      return;
    }
    request.getSession().setAttribute(SAVED_REDIRECT, redirectUri.trim());
  }

  private void updateAuthSuccessCount(Authentication authentication) {
    UserDetails principal = (UserDetails) authentication.getPrincipal();
    WebAuthenticationDetails details = (WebAuthenticationDetails) authentication.getDetails();
    userRepository.updateAuthSucceedInfo(
        principal.getId(), details.getGeoLocation().getIp(), details.getAuthenticationTime());
  }

  protected final void clearAuthenticationAttributes(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    if (session != null) {
      session.removeAttribute(SecretType.LOGIN.getKey());
      session.removeAttribute(CAPTCHA_CODE_SESSION);
      session.removeAttribute(WebAttributes.AUTHENTICATION_EXCEPTION);
    }
  }

  private void fillPrincipal(
      Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
    WebAuthenticationDetails details = (WebAuthenticationDetails) authentication.getDetails();
    details.setAuthenticationProvider(geAuthType(authentication));
    SecurityContext securityContext = SecurityContextHolder.getContext();
    securityContext.setAuthentication(authentication);
    securityContextRepository.saveContext(securityContext, request, response);
  }

  public AuthenticationProvider geAuthType(Authentication authentication) {
    if (authentication instanceof UsernamePasswordAuthenticationToken) {
      return USERNAME_PASSWORD;
    }
    if (authentication instanceof IdentityProviderAuthentication providerAuthentication) {
      IdentityProviderType type = providerAuthentication.getProviderType();
      return new AuthenticationProvider(type.value(), type.name());
    }
    if (authentication instanceof OtpAuthentication otpAuthentication) {
      String type = otpAuthentication.getType();
      return new AuthenticationProvider(type, "");
    }
    logger.warn(Messages.get("log.portal.authentication.unsupported_type"));
    throw new IllegalArgumentException(
        Messages.get("error.portal.authentication.unsupported_type"));
  }

  private final SecurityContextRepository securityContextRepository =
      new HttpSessionSecurityContextRepository();

  private final UserRepository userRepository;

  private final AuditEventPublish auditEventPublish;

  private final BindIdentityProviderTemplate bindIdentityProviderTemplate;

  public PortalAuthenticationSuccessHandler(
      UserRepository userRepository, AuditEventPublish auditEventPublish) {
    this.userRepository = userRepository;
    this.auditEventPublish = auditEventPublish;
    this.bindIdentityProviderTemplate = new BindIdentityProviderTemplate();
  }
}
