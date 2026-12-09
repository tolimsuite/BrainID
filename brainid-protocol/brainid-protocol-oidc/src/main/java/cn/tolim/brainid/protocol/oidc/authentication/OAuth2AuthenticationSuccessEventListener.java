package cn.tolim.brainid.protocol.oidc.authentication;

import static cn.tolim.brainid.protocol.oidc.constant.OidcProtocolConstants.ID_TOKEN;

import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.audit.event.type.EventType;
import java.security.Principal;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.NonNull;
import org.springframework.context.ApplicationListener;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AccessTokenAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.oidc.authentication.OidcLogoutAuthenticationToken;
import org.springframework.util.Assert;

@SuppressWarnings("AlibabaClassNamingShouldBeCamel")
public class OAuth2AuthenticationSuccessEventListener
    implements ApplicationListener<AuthenticationSuccessEvent> {

  @Override
  public void onApplicationEvent(@NonNull AuthenticationSuccessEvent event) {

    if (event.getAuthentication() instanceof OAuth2AccessTokenAuthenticationToken authorization) {
      OAuth2Authorization token =
          authorizationService.findByToken(
              authorization.getAccessToken().getTokenValue(), OAuth2TokenType.ACCESS_TOKEN);
      if (!Objects.isNull(token)
          && !Objects.isNull(token.getAttribute(Principal.class.getName()))) {
        Authentication principal = token.getAttribute(Principal.class.getName());
        if (!Objects.isNull(principal)) {
          Target target =
              Target.builder()
                  .id(authorization.getRegisteredClient().getId())
                  .type(TargetType.APPLICATION)
                  .name(authorization.getRegisteredClient().getClientName())
                  .build();
          auditEventPublish.publish(
              EventType.APP_SSO, principal, EventStatus.SUCCESS, List.of(target));
        }
      }
    }
    if (event.getAuthentication() instanceof OidcLogoutAuthenticationToken authorization) {
      OAuth2Authorization token =
          authorizationService.findByToken(authorization.getIdTokenHint(), ID_TOKEN);
      if (!Objects.isNull(token)
          && !Objects.isNull(token.getAttribute(Principal.class.getName()))) {
        Authentication principal = token.getAttribute(Principal.class.getName());
        if (!Objects.isNull(principal)) {
          Target target =
              Target.builder()
                  .id(token.getRegisteredClientId())
                  .name(token.getPrincipalName())
                  .type(TargetType.APPLICATION)
                  .build();
          auditEventPublish.publish(
              EventType.APP_SLO, principal, EventStatus.SUCCESS, List.of(target));
        }
      }
    }
  }

  private final AuditEventPublish auditEventPublish;

  private final OAuth2AuthorizationService authorizationService;

  public OAuth2AuthenticationSuccessEventListener(
      AuditEventPublish auditEventPublish, OAuth2AuthorizationService authorizationService) {
    Assert.notNull(auditEventPublish, "auditEventPublish must not be null ");
    Assert.notNull(authorizationService, "authorizationService must not be null ");
    this.auditEventPublish = auditEventPublish;
    this.authorizationService = authorizationService;
  }
}
