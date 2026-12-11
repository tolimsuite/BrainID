package cn.tolim.brainid.portal.authentication;

import static cn.tolim.brainid.audit.event.type.EventType.LOGIN_PORTAL;

import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.authentication.AuthenticationProvider;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetailsSource;
import cn.tolim.brainid.support.security.oidc.OidcLogoutAttributes;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.WebAttributes;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

public class PortalOidcLoginSuccessHandler implements AuthenticationSuccessHandler {

  @Override
  public void onAuthenticationSuccess(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication)
      throws IOException {
    OidcUser oidcUser = (OidcUser) authentication.getPrincipal();
    UserDetails principal;
    try {
      principal = (UserDetails) userDetailsService.loadUserByUsername(oidcUser.getSubject());
    } catch (UsernameNotFoundException e) {
      response.sendError(
          HttpStatus.FORBIDDEN.value(),
          Messages.get("error.portal.userdetail.invalid_credentials"));
      return;
    }
    if (!principal.isEnabled()
        || !principal.isAccountNonLocked()
        || !principal.isAccountNonExpired()
        || !principal.isCredentialsNonExpired()) {
      response.sendError(
          HttpStatus.FORBIDDEN.value(),
          Messages.get("error.portal.userdetail.invalid_credentials"));
      return;
    }
    clearAuthenticationException(request);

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
    response.sendRedirect("/");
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

  private final SecurityContextRepository securityContextRepository =
      new HttpSessionSecurityContextRepository();

  private final UserDetailsService userDetailsService;

  private final UserRepository userRepository;

  private final AuditEventPublish auditEventPublish;

  private final WebAuthenticationDetailsSource authenticationDetailsSource;

  public PortalOidcLoginSuccessHandler(
      UserDetailsService userDetailsService,
      UserRepository userRepository,
      AuditEventPublish auditEventPublish,
      WebAuthenticationDetailsSource authenticationDetailsSource) {
    this.userDetailsService = userDetailsService;
    this.userRepository = userRepository;
    this.auditEventPublish = auditEventPublish;
    this.authenticationDetailsSource = authenticationDetailsSource;
  }
}
