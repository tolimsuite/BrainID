package cn.tolim.brainid.core.security.password.task.impl;

import static cn.tolim.brainid.core.setting.PasswordPolicySettingConstants.PASSWORD_POLICY_DEFAULT_SETTINGS;
import static cn.tolim.brainid.core.setting.PasswordPolicySettingConstants.PASSWORD_POLICY_VALID_DAYS;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.core.security.password.task.PasswordExpireTask;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.trace.Trace;
import java.time.LocalDateTime;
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

    int expireDays = getExpireDays();
    userRepository.lockPasswordExpiredUsers(
        UserStatus.EXPIRED_LOCKED,
        UserStatus.PASSWORD_EXPIRED_LOCKED,
        LocalDateTime.now().minusDays(expireDays));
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
