package cn.tolim.brainid.portal.authentication;

import static cn.tolim.brainid.core.context.ContextService.getLoginFailureDuration;
import static cn.tolim.brainid.core.security.util.SecurityUtils.getFailureMessage;
import static cn.tolim.brainid.support.security.userdetails.UserType.USER;

import cn.tolim.brainid.audit.entity.Actor;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.core.context.ContextService;
import cn.tolim.brainid.portal.service.UserService;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;

public class PortalAuthenticationFailureEventListener
    implements ApplicationListener<AbstractAuthenticationFailureEvent> {

  private static final Logger logger =
      LoggerFactory.getLogger(PortalAuthenticationFailureEventListener.class);
  private static final String LOGIN_FAILURE_KEY_PREFIX = "brainid:portal:login_failure:";

  @Override
  public void onApplicationEvent(@NonNull AbstractAuthenticationFailureEvent event) {
    AuditEventPublish publish = ApplicationContextHelp.getBean(AuditEventPublish.class);
    String content = getFailureMessage(event);
    logger.warn(Messages.get("log.portal.authentication.failed"));
    String principal = null;
    Object eventPrincipal = event.getAuthentication().getPrincipal();
    if (eventPrincipal instanceof String value) {
      principal = value;
    } else if (eventPrincipal instanceof UserDetails details) {
      principal = details.getUsername();
    } else if (eventPrincipal
        instanceof org.springframework.security.core.userdetails.UserDetails details) {
      principal = details.getUsername();
    }
    if (StringUtils.isNotBlank(principal)) {
      Optional<UserEntity> optional = getUserService().findByUsernameOrPhoneOrEmail(principal);
      if (optional.isEmpty()) {
        logger.warn(Messages.get("log.portal.authentication.unknown_account"));
        return;
      }
      UserEntity user = optional.get();
      Actor actor = Actor.builder().id(user.getId()).type(USER).build();
      publish.publish(
          EventType.LOGIN_PORTAL, content + ": " + user.getUsername(), actor, EventStatus.FAIL);
      updateLoginFailCount(user);
    }
  }

  private void updateLoginFailCount(UserEntity user) {
    Integer maximum = ContextService.getLoginFailureCount();
    StringRedisTemplate redisTemplate = ApplicationContextHelp.getBean(StringRedisTemplate.class);
    String key = LOGIN_FAILURE_KEY_PREFIX + user.getId();
    Long loginFailCount = redisTemplate.opsForValue().increment(key);
    if (loginFailCount != null && loginFailCount == 1L) {
      redisTemplate.expire(key, Duration.ofMinutes(getLoginFailureDuration()));
    }
    if (loginFailCount != null && loginFailCount > maximum) {
      UserRepository userRepository = getUserRepository();
      user.setStatus(UserStatus.LOCKED);
      user.setLockExpiredTime(LocalDateTime.now());
      userRepository.save(user);
      redisTemplate.delete(key);
    }
  }

  private UserRepository getUserRepository() {
    return ApplicationContextHelp.getBean(UserRepository.class);
  }

  private UserService getUserService() {
    return ApplicationContextHelp.getBean(UserService.class);
  }
}
