package cn.tolim.brainid.uc.authentication;

import static cn.tolim.brainid.audit.event.type.EventType.LOGOUT_UC_UC;

import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import com.google.common.collect.Lists;
import java.util.List;
import org.jspecify.annotations.NonNull;
import org.springframework.context.ApplicationListener;
import org.springframework.security.authentication.event.LogoutSuccessEvent;

public class UcLogoutSuccessEventListener implements ApplicationListener<LogoutSuccessEvent> {

  @Override
  public void onApplicationEvent(@NonNull LogoutSuccessEvent event) {
    if (!(event.getAuthentication().getPrincipal() instanceof UserDetails principal)) {
      return;
    }
    AuditEventPublish auditEventPublish = ApplicationContextHelp.getBean(AuditEventPublish.class);
    List<Target> targets =
        Lists.newArrayList(
            Target.builder()
                .type(TargetType.UC)
                .id(principal.getId())
                .name(principal.getUsername())
                .build());
    auditEventPublish.publish(
        LOGOUT_UC_UC, event.getAuthentication(), EventStatus.SUCCESS, targets);
  }
}
