package cn.tolim.brainid.core.security.password.task.impl;

import static cn.tolim.brainid.core.message.MsgVariable.EXPIRE_DAYS;
import static cn.tolim.brainid.core.setting.PasswordPolicySettingConstants.*;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.core.message.mail.MailMsgEventPublish;
import cn.tolim.brainid.core.message.sms.SmsMsgEventPublish;
import cn.tolim.brainid.core.security.password.task.PasswordExpireTask;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.trace.Trace;
import com.google.common.collect.Maps;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Example;
import org.springframework.scheduling.annotation.Scheduled;

@RequiredArgsConstructor
public class PasswordExpireWarnTask implements PasswordExpireTask {
  private final Logger logger = LoggerFactory.getLogger(PasswordExpireWarnTask.class);

  @Trace
  @Lock(throwException = false)
  @Scheduled(cron = "0 0 0 * * ?")
  @Override
  public void execute() {
    logger.info(Messages.get("log.core.task.password_expire_warn.started"));
    int expireDays = getExpireDays();
    int expireWarnDays = getWarnExpireDays();

    List<UserEntity> list =
        userRepository.findAll(Example.of(new UserEntity().setStatus(UserStatus.ENABLED)));

    for (UserEntity user : list) {
      if (user.getLastUpdatePasswordTime() == null) {
        continue;
      }

      LocalDate expiredDate =
          user.getLastUpdatePasswordTime()
              .atOffset(ZoneOffset.MAX)
              .plusDays(expireDays)
              .toLocalDate();

      if (user.getLastUpdatePasswordTime().plusDays(expireWarnDays).isBefore(LocalDateTime.now())) {

        if (StringUtils.isNotBlank(user.getEmail())) {
          logger.info(
              Messages.get("log.core.task.password_expire_warn.email", user.getUsername()));
          HashMap<String, Object> map = Maps.newHashMap();

          map.put(EXPIRE_DAYS, ChronoUnit.DAYS.between(LocalDate.now(), expiredDate));
          mailMsgEventPublish.publish(MailType.PASSWORD_SOON_EXPIRED_REMIND, user.getEmail(), map);
        }

        if (StringUtils.isNotBlank(user.getPhone())) {
          logger.info(
              Messages.get("log.core.task.password_expire_warn.sms", user.getUsername()));
          LinkedHashMap<String, String> map = Maps.newLinkedHashMap();

          map.put(
              EXPIRE_DAYS,
              String.valueOf(ChronoUnit.DAYS.between(LocalDate.now(), expiredDate)));
          smsMsgEventPublish.publish(SmsType.PASSWORD_SOON_EXPIRED_REMIND, user.getPhone(), map);
        }
      }
    }
    logger.info(Messages.get("log.core.task.password_expire_warn.finished"));
  }

  private Integer getWarnExpireDays() {
    SettingEntity beforeExpireDaysSetting =
        settingRepository.findByName(PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS);
    String beforeExpireDays =
        Objects.isNull(beforeExpireDaysSetting)
            ? PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS)
            : beforeExpireDaysSetting.getValue();
    return Integer.valueOf(beforeExpireDays);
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

  private final MailMsgEventPublish mailMsgEventPublish;

  private final SmsMsgEventPublish smsMsgEventPublish;
}
