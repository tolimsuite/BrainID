package cn.tolim.brainid.mgt.authentication;

import static cn.tolim.brainid.core.security.util.SecurityUtils.getFailureMessage;

import cn.tolim.brainid.audit.entity.Actor;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.communal.entity.setting.AdministratorEntity;
import cn.tolim.brainid.communal.repository.setting.AdministratorRepository;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;

public class MgtAuthenticationFailureEventListener
    implements ApplicationListener<AbstractAuthenticationFailureEvent> {
  private final Logger logger =
      LoggerFactory.getLogger(MgtAuthenticationFailureEventListener.class);

  @Override
  public void onApplicationEvent(@NonNull AbstractAuthenticationFailureEvent event) {

    AuditEventPublish publish = ApplicationContextHelp.getBean(AuditEventPublish.class);
    String content = getFailureMessage(event);
    logger.warn("Administrator authentication failed");
    String principal = getPrincipal(event);
    if (StringUtils.isNotBlank(principal)) {
      Optional<AdministratorEntity> optional =
          getAdministratorRepository().findByUsername(principal);
      if (optional.isEmpty()) {

        optional = getAdministratorRepository().findByPhone(principal);
        if (optional.isEmpty()) {

          optional = getAdministratorRepository().findByEmail(principal);
        }
      }
      if (optional.isEmpty()) {
        logger.warn("Authentication failed for an unknown administrator account");
        return;
      }
      AdministratorEntity administrator = optional.get();
      Actor actor = Actor.builder().id(administrator.getId()).type(UserType.ADMIN).build();
      publish.publish(EventType.LOGIN_MGT, content, actor, EventStatus.FAIL);
    }
  }

  private static String getPrincipal(AbstractAuthenticationFailureEvent event) {
    Object eventPrincipal = event.getAuthentication().getPrincipal();
    if (eventPrincipal instanceof String value) {
      return value;
    }
    if (eventPrincipal instanceof UserDetails details) {
      return details.getUsername();
    }
    if (eventPrincipal
        instanceof org.springframework.security.core.userdetails.UserDetails details) {
      return details.getUsername();
    }
    return null;
  }

  private AdministratorRepository getAdministratorRepository() {
    return ApplicationContextHelp.getBean(AdministratorRepository.class);
  }
}
