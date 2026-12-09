package cn.tolim.brainid.protocol.oidc.authentication;

import cn.tolim.brainid.audit.event.AuditEventPublish;
import org.jspecify.annotations.NonNull;
import org.springframework.context.ApplicationListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.util.Assert;

public class OAuth2AuthenticationFailureEventListener
    implements ApplicationListener<AbstractAuthenticationFailureEvent> {

  @Override
  public void onApplicationEvent(@NonNull AbstractAuthenticationFailureEvent event) {}

  private final AuditEventPublish auditEventPublish;

  public OAuth2AuthenticationFailureEventListener(AuditEventPublish auditEventPublish) {
    Assert.notNull(auditEventPublish, "auditEventPublish must not be null ");
    this.auditEventPublish = auditEventPublish;
  }
}
