package cn.tolim.brainid.portal.authentication;

import static cn.tolim.brainid.audit.event.type.EventType.LOGIN_PORTAL;

import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.portal.service.UserService;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.authentication.AuthenticationProvider;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetailsSource;
import cn.tolim.brainid.support.security.oidc.OidcLogoutAttributes;
import cn.tolim.brainid.support.security.oidc.RedisOidcSessionRegistry;
import cn.tolim.brainid.support.security.savedredirect.HttpSessionRedirectCache;
import cn.tolim.brainid.support.security.savedredirect.RedirectCache;
import cn.tolim.brainid.support.security.savedredirect.SavedRedirect;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.oidc.session.OidcSessionRegistry;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.WebAttributes;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.HtmlUtils;

public class PortalOidcLoginSuccessHandler implements AuthenticationSuccessHandler {

  @Override
  public void onAuthenticationSuccess(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication)
      throws IOException {
    OidcUser oidcUser = (OidcUser) authentication.getPrincipal();
    UserDetails principal = userService.getUserDetails(oidcUser.getSubject());
    if (principal == null) {
      redirectToForbidden(request, response, oidcUser);
      return;
    }
    if (!principal.isEnabled()
        || !principal.isAccountNonLocked()
        || !principal.isAccountNonExpired()
        || !principal.isCredentialsNonExpired()) {
      redirectToForbidden(request, response, oidcUser);
      return;
    }
    clearAuthenticationException(request);
    rekeyOidcSession(request);

    WebAuthenticationDetails details = authenticationDetailsSource.buildDetails(request);
    details.setAuthenticationProvider(new AuthenticationProvider("oidc", "OIDC"));
    UsernamePasswordAuthenticationToken localAuthentication =
        UsernamePasswordAuthenticationToken.authenticated(
            principal, null, principal.getAuthorities());
    localAuthentication.setDetails(details);

    SecurityContext securityContext = SecurityContextHolder.createEmptyContext();
    securityContext.setAuthentication(localAuthentication);
    SecurityContextHolder.setContext(securityContext);
    securityContextRepository.saveContext(securityContext, request, response);

    storeIdToken(request, oidcUser);
    userRepository.updateAuthSucceedInfo(
        principal.getId(), details.getGeoLocation().getIp(), details.getAuthenticationTime());
    auditEventPublish.publish(
        LOGIN_PORTAL,
        localAuthentication,
        EventStatus.SUCCESS,
        List.of(
            Target.builder()
                .type(TargetType.PORTAL)
                .id(principal.getId())
                .name(principal.getUsername())
                .build()));
    resumeAfterLogin(request, response);
  }

  private void resumeAfterLogin(HttpServletRequest request, HttpServletResponse response)
      throws IOException {
    RedirectCache redirectCache = new HttpSessionRedirectCache();
    SavedRedirect savedRedirect = redirectCache.getRedirect(request, response);
    redirectCache.removeRedirect(request, response);
    if (savedRedirect == null
        || !StringUtils.hasText(savedRedirect.getAction())
        || !savedRedirect.getAction().startsWith("/")
        || savedRedirect.getAction().startsWith("//")) {
      response.sendRedirect("/");
      return;
    }
    if ("POST".equalsIgnoreCase(savedRedirect.getMethod())) {
      sendPostResume(response, savedRedirect);
      return;
    }
    if (!"GET".equalsIgnoreCase(savedRedirect.getMethod())) {
      response.sendRedirect("/");
      return;
    }
    if (StringUtils.hasText(savedRedirect.getRawQuery())) {
      response.sendRedirect(savedRedirect.getAction() + "?" + savedRedirect.getRawQuery());
      return;
    }
    UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(savedRedirect.getAction());
    savedRedirect.getParameters().stream()
        .filter(parameter -> Objects.nonNull(parameter.getKey()))
        .forEach(parameter -> builder.queryParam(parameter.getKey(), parameter.getValue()));
    response.sendRedirect(builder.build().encode().toUriString());
  }

  private void sendPostResume(HttpServletResponse response, SavedRedirect savedRedirect)
      throws IOException {
    StringBuilder html = new StringBuilder();
    html.append("<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><title>Continue</title></head><body>");
    html.append("<form id=\"resumeForm\" method=\"post\" action=\"")
        .append(HtmlUtils.htmlEscape(savedRedirect.getAction()))
        .append("\">");
    savedRedirect.getParameters().stream()
        .filter(parameter -> Objects.nonNull(parameter.getKey()))
        .forEach(
            parameter ->
                html.append("<input type=\"hidden\" name=\"")
                    .append(HtmlUtils.htmlEscape(parameter.getKey()))
                    .append("\" value=\"")
                    .append(
                        HtmlUtils.htmlEscape(
                            Objects.toString(parameter.getValue(), ""), "UTF-8"))
                    .append("\"/>"));
    html.append("</form><script>document.getElementById('resumeForm').submit();</script></body></html>");
    response.setCharacterEncoding("UTF-8");
    response.setContentType("text/html;charset=UTF-8");
    response.getWriter().write(html.toString());
  }

  private void redirectToForbidden(
      HttpServletRequest request, HttpServletResponse response, OidcUser oidcUser)
      throws IOException {
    OidcIdToken idToken = oidcUser.getIdToken();
    HttpSession session = request.getSession(false);
    if (session != null) {
      session.invalidate();
    }
    SecurityContextHolder.clearContext();
    if (idToken == null
        || !StringUtils.hasText(authBaseUrl)
        || !StringUtils.hasText(forbiddenRedirectUri)) {
      response.sendError(
          HttpStatus.FORBIDDEN.value(),
          Messages.get("error.portal.userdetail.invalid_credentials"));
      return;
    }
    response.sendRedirect(
        UriComponentsBuilder.fromUriString(
                org.apache.commons.lang3.StringUtils.removeEnd(authBaseUrl, "/") + "/connect/logout")
            .queryParam("id_token_hint", idToken.getTokenValue())
            .queryParam("client_id", "portal")
            .queryParam("post_logout_redirect_uri", forbiddenRedirectUri)
            .build()
            .encode()
            .toUriString());
  }

  private void clearAuthenticationException(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    if (session != null) {
      session.removeAttribute(WebAttributes.AUTHENTICATION_EXCEPTION);
    }
  }

  private void storeIdToken(HttpServletRequest request, OidcUser oidcUser) {
    OidcIdToken idToken = oidcUser.getIdToken();
    if (idToken != null) {
      request
          .getSession()
          .setAttribute(OidcLogoutAttributes.ID_TOKEN_ATTRIBUTE, idToken.getTokenValue());
    }
  }

  private void rekeyOidcSession(HttpServletRequest request) {
    String previousSessionId = request.getRequestedSessionId();
    String currentSessionId = request.getSession().getId();
    if (!StringUtils.hasText(previousSessionId)
        || previousSessionId.equals(currentSessionId)
        || !(oidcSessionRegistry instanceof RedisOidcSessionRegistry redisSessionRegistry)) {
      return;
    }
    redisSessionRegistry.rekeySession(previousSessionId, currentSessionId);
  }

  private final SecurityContextRepository securityContextRepository =
      new HttpSessionSecurityContextRepository();

  private final UserService userService;

  private final UserRepository userRepository;

  private final AuditEventPublish auditEventPublish;

  private final WebAuthenticationDetailsSource authenticationDetailsSource;

  private final OidcSessionRegistry oidcSessionRegistry;

  private final String authBaseUrl;

  private final String forbiddenRedirectUri;

  public PortalOidcLoginSuccessHandler(
      UserService userService,
      UserRepository userRepository,
      AuditEventPublish auditEventPublish,
      WebAuthenticationDetailsSource authenticationDetailsSource,
      OidcSessionRegistry oidcSessionRegistry,
      String authBaseUrl,
      String forbiddenRedirectUri) {
    this.userService = userService;
    this.userRepository = userRepository;
    this.auditEventPublish = auditEventPublish;
    this.authenticationDetailsSource = authenticationDetailsSource;
    this.oidcSessionRegistry = oidcSessionRegistry;
    this.authBaseUrl = authBaseUrl;
    this.forbiddenRedirectUri = forbiddenRedirectUri;
  }
}
