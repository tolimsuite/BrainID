package cn.tolim.brainid.protocol.jwt.authentication;

import static cn.tolim.brainid.audit.event.type.EventType.APP_SSO;

import cn.tolim.brainid.application.jwt.model.JwtProtocolConfig;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import java.util.List;
import org.jspecify.annotations.NonNull;
import org.springframework.context.ApplicationListener;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.util.Assert;

public class JwtAuthenticationSuccessEventListener
    implements ApplicationListener<AuthenticationSuccessEvent> {

  @Override
  public void onApplicationEvent(@NonNull AuthenticationSuccessEvent event) {

    if (event.getAuthentication() instanceof JwtAuthenticationToken authentication) {
      JwtProtocolConfig config = authentication.getConfig();
      auditEventPublish.publish(
          APP_SSO,
          (Authentication) authentication.getPrincipal(),
          EventStatus.SUCCESS,
          List.of(
              Target.builder()
                  .id(config.getAppId())
                  .type(TargetType.APPLICATION)
                  .name(config.getAppName())
                  .build()));
    }
  }

  private final AuditEventPublish auditEventPublish;

  public JwtAuthenticationSuccessEventListener(AuditEventPublish auditEventPublish) {
    Assert.notNull(auditEventPublish, "auditEventPublish must not be null ");
    this.auditEventPublish = auditEventPublish;
  }
}
