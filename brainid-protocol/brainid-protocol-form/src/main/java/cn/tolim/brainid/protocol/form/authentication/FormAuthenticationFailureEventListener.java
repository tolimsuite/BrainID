package cn.tolim.brainid.protocol.form.authentication;

import static cn.tolim.brainid.audit.event.type.EventType.APP_SSO;

import cn.tolim.brainid.application.form.model.FormProtocolConfig;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.protocol.form.exception.FormAuthenticationException;
import java.util.List;
import org.jspecify.annotations.NonNull;
import org.springframework.context.ApplicationListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.util.Assert;

public class FormAuthenticationFailureEventListener
    implements ApplicationListener<AbstractAuthenticationFailureEvent> {

  @Override
  public void onApplicationEvent(@NonNull AbstractAuthenticationFailureEvent event) {
    if (event.getException() instanceof FormAuthenticationException) {
      FormRequestAuthenticationToken authentication =
          (FormRequestAuthenticationToken) event.getAuthentication();
      FormProtocolConfig config = authentication.getConfig();
      auditEventPublish.publish(
          APP_SSO,
          authentication,
          EventStatus.FAIL,
          List.of(
              Target.builder()
                  .id(config.getAppId())
                  .type(TargetType.APPLICATION)
                  .name(config.getAppName())
                  .build()));
    }
  }

  private final AuditEventPublish auditEventPublish;

  public FormAuthenticationFailureEventListener(AuditEventPublish auditEventPublish) {
    Assert.notNull(auditEventPublish, "auditEventPublish must not be null ");
    this.auditEventPublish = auditEventPublish;
  }
}
