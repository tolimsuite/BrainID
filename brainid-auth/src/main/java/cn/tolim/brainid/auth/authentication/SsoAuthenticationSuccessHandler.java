package cn.tolim.brainid.auth.authentication;

import static cn.tolim.brainid.audit.event.type.EventType.LOGIN_PORTAL;
import static cn.tolim.brainid.authentication.core.constant.AuthenticationConstants.BIND_REDIRECT;
import static cn.tolim.brainid.support.constant.BrainIdConstants.CAPTCHA_CODE_SESSION;
import static cn.tolim.brainid.support.context.ServletContextService.isHtmlRequest;
import static cn.tolim.brainid.support.security.authentication.AuthenticationProvider.USERNAME_PASSWORD;

import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.core.security.cookie.BrainIdCookieWriter;
import cn.tolim.brainid.support.constant.BrainIdConstants;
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
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

public class SsoAuthenticationSuccessHandler extends SavedRequestAwareAuthenticationSuccessHandler {

  private static final Logger logger =
      LoggerFactory.getLogger(SsoAuthenticationSuccessHandler.class);

  private static final String REQUIRE_USER_BIND = "require_user_bind";

  @Override
  public void onAuthenticationSuccess(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication)
      throws IOException, ServletException {
    boolean isHtmlRequest = isHtmlRequest(request);
    HttpSession session = request.getSession(false);
    if (session != null) {
      session.removeAttribute(SecretType.LOGIN.getKey());
      session.removeAttribute(CAPTCHA_CODE_SESSION);
    }
    super.clearAuthenticationAttributes(request);
    if (response.isCommitted()) {
      return;
    }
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
    writeLastLoginIdentityCookie(authentication, response);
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
        return;
      }
      super.onAuthenticationSuccess(request, response, authentication);
      return;
    }
    HttpResponseUtils.flushResponseJson(response, HttpStatus.OK.value(), ApiRestResult.ok());
  }

  private void writeLastLoginIdentityCookie(
      Authentication authentication, HttpServletResponse response) {
    String masked = BrainIdCookieWriter.maskLoginIdentity(authentication.getName());
    if (masked.isEmpty()) {
      return;
    }
    BrainIdCookieWriter.write(
        response,
        BrainIdConstants.LAST_LOGIN_IDENTITY_COOKIE_NAME,
        BrainIdCookieWriter.encodeCookieValue(masked),
        this.cookieDomain,
        Duration.ofDays(180),
        false,
        "Lax");
  }

  private void updateAuthSuccessCount(Authentication authentication) {
    UserDetails principal = (UserDetails) authentication.getPrincipal();
    WebAuthenticationDetails details = (WebAuthenticationDetails) authentication.getDetails();
    userRepository.updateAuthSucceedInfo(
        principal.getId(), details.getGeoLocation().getIp(), details.getAuthenticationTime());
  }

  private void fillPrincipal(
      Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
    WebAuthenticationDetails details = (WebAuthenticationDetails) authentication.getDetails();
    details.setAuthenticationProvider(getAuthType(authentication));
    SecurityContext securityContext = SecurityContextHolder.getContext();
    securityContext.setAuthentication(authentication);
    securityContextRepository.saveContext(securityContext, request, response);
  }

  private AuthenticationProvider getAuthType(Authentication authentication) {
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

  private final String cookieDomain;

  private final BindIdentityProviderTemplate bindIdentityProviderTemplate =
      new BindIdentityProviderTemplate();

  public SsoAuthenticationSuccessHandler(
      UserRepository userRepository, AuditEventPublish auditEventPublish, String cookieDomain) {
    this.userRepository = userRepository;
    this.auditEventPublish = auditEventPublish;
    this.cookieDomain = cookieDomain;
    setDefaultTargetUrl("/");
  }
}
