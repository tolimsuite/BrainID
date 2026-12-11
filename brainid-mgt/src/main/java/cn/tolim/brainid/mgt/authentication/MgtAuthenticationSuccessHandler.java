package cn.tolim.brainid.mgt.authentication;

import static cn.tolim.brainid.audit.event.type.EventType.LOGIN_MGT;
import static cn.tolim.brainid.support.constant.BrainIdConstants.CAPTCHA_CODE_SESSION;
import static cn.tolim.brainid.support.security.authentication.AuthenticationProvider.USERNAME_PASSWORD;

import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderAuthentication;
import cn.tolim.brainid.authentication.core.authentication.OtpAuthentication;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.support.enums.SecretType;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.security.authentication.AuthenticationProvider;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import cn.tolim.brainid.support.security.constant.SecurityConstants;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.util.HttpResponseUtils;
import com.google.common.collect.Lists;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

public class MgtAuthenticationSuccessHandler implements AuthenticationSuccessHandler {

  @Override
  public void onAuthenticationSuccess(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication) {
    ApiRestResult<String> result = ApiRestResult.<String>builder().result("success").build();
    request.getSession().removeAttribute(SecretType.LOGIN.getKey());
    request.getSession().removeAttribute(CAPTCHA_CODE_SESSION);
    UserDetails principal = (UserDetails) authentication.getPrincipal();

    fillPrincipal(authentication, request, response);

    updateAuthSuccessCount(authentication);

    List<Target> targets =
        Lists.newArrayList(
            Target.builder()
                .type(TargetType.MGT)
                .id(principal.getId())
                .name(principal.getUsername())
                .build());
    auditEventPublish.publish(LOGIN_MGT, authentication, EventStatus.SUCCESS, targets);

    if (Boolean.TRUE.equals(principal.getNeedChangePassword())) {
      HttpResponseUtils.flushResponseJson(
          response,
          HttpStatus.OK.value(),
          ApiRestResult.ok().status(SecurityConstants.REQUIRE_RESET_PASSWORD));
      return;
    }

    HttpResponseUtils.flushResponseJson(response, HttpStatus.OK.value(), result);
  }

  private void fillPrincipal(
      Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
    WebAuthenticationDetails details = (WebAuthenticationDetails) authentication.getDetails();

    details.setAuthenticationProvider(geAuthType(authentication));
    SecurityContext securityContext = SecurityContextHolder.getContext();
    securityContext.setAuthentication(authentication);
    securityContextRepository.saveContext(securityContext, request, response);
  }

  private void updateAuthSuccessCount(Authentication authentication) {

    UserDetails principal = (UserDetails) authentication.getPrincipal();
    WebAuthenticationDetails details = (WebAuthenticationDetails) authentication.getDetails();
    administratorRepository.updateAuthSucceedInfo(
        principal.getId(), details.getGeoLocation().getIp(), details.getAuthenticationTime());
  }

  public static AuthenticationProvider geAuthType(Authentication authentication) {

    if (authentication instanceof UsernamePasswordAuthenticationToken) {
      return USERNAME_PASSWORD;
    }

    if (authentication instanceof IdentityProviderAuthentication) {
      IdentityProviderType type =
          ((IdentityProviderAuthentication) authentication).getProviderType();
      return new AuthenticationProvider(type.value(), type.name());
    }

    if (authentication instanceof OtpAuthentication) {
      String type = ((OtpAuthentication) authentication).getType();
      return new AuthenticationProvider(type, "");
    }
    throw new IllegalArgumentException(Messages.get("error.mgt.auth.unsupported_type"));
  }

  private final SecurityContextRepository securityContextRepository =
      new HttpSessionSecurityContextRepository();
  private final UserRepository administratorRepository;
  private final AuditEventPublish auditEventPublish;

  public MgtAuthenticationSuccessHandler(
      UserRepository administratorRepository, AuditEventPublish auditEventPublish) {
    this.administratorRepository = administratorRepository;
    this.auditEventPublish = auditEventPublish;
  }
}
