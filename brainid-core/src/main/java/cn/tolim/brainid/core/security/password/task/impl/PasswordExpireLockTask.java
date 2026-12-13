package cn.tolim.brainid.core.security.password.task.impl;

import static cn.tolim.brainid.core.setting.PasswordPolicySettingConstants.PASSWORD_POLICY_DEFAULT_SETTINGS;
import static cn.tolim.brainid.core.setting.PasswordPolicySettingConstants.PASSWORD_POLICY_VALID_DAYS;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.core.security.password.task.PasswordExpireTask;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.trace.Trace;
import com.google.common.collect.Lists;
import java.time.LocalDateTime;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

@RequiredArgsConstructor
public class PasswordExpireLockTask implements PasswordExpireTask {

  private final Logger logger = LoggerFactory.getLogger(PasswordExpireLockTask.class);

  @Trace
  @Lock(throwException = false)
  @Scheduled(cron = "0 0 0 * * ?")
  @Override
  public void execute() {
    logger.info(Messages.get("log.core.task.password_expire_lock.started"));

    List<UserEntity> list =
        userRepository.findAllByStatusIn(
            Lists.newArrayList(UserStatus.PASSWORD_EXPIRED_LOCKED, UserStatus.EXPIRED_LOCKED));
    Iterator<UserEntity> iterator = list.iterator();
    while (!list.isEmpty()) {
      UserEntity user = iterator.next();

      int expireDays = getExpireDays();
      if (user.getLastUpdatePasswordTime().plusDays(expireDays).isBefore(LocalDateTime.now())) {
        user.setStatus(UserStatus.PASSWORD_EXPIRED_LOCKED);
        userRepository.save(user);
        logger.info(
            Messages.get("log.core.task.password_expire_lock.locked", user.getUsername()));
        iterator.remove();
      }
      iterator = list.iterator();
    }
    logger.info(Messages.get("log.core.task.password_expire_lock.finished"));
  }

  private Integer getExpireDays() {
    SettingEntity expireDaysSetting = settingRepository.findByName(PASSWORD_POLICY_VALID_DAYS);
    String expireDays =
        Objects.isNull(expireDaysSetting)
            ? PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_VALID_DAYS)
            : expireDaysSetting.getValue();
    return Integer.parseInt(expireDays);
  }

  private final SettingRepository settingRepository;

  private final UserRepository userRepository;
}
