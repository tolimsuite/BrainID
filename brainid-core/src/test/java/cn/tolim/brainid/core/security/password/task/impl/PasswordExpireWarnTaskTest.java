package cn.tolim.brainid.core.security.password.task.impl;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.core.message.mail.MailMsgEventPublish;
import cn.tolim.brainid.core.message.sms.SmsMsgEventPublish;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Example;

class PasswordExpireWarnTaskTest {

  private final SettingRepository settingRepository = mock(SettingRepository.class);
  private final UserRepository userRepository = mock(UserRepository.class);
  private final MailMsgEventPublish mailMsgEventPublish = mock(MailMsgEventPublish.class);
  private final SmsMsgEventPublish smsMsgEventPublish = mock(SmsMsgEventPublish.class);
  private final PasswordExpireWarnTask task =
      new PasswordExpireWarnTask(
          settingRepository, userRepository, mailMsgEventPublish, smsMsgEventPublish);

  @Test
  void skipsEnabledUsersWithoutPasswordChangeTimeAndKeepsRemindingOthers() {
    UserEntity withoutTime =
        new UserEntity()
            .setUsername("without-time")
            .setStatus(UserStatus.ENABLED)
            .setEmail("without-time@example.com");
    UserEntity expiring =
        new UserEntity()
            .setUsername("expiring")
            .setStatus(UserStatus.ENABLED)
            .setLastUpdatePasswordTime(LocalDateTime.now().minusDays(119))
            .setEmail("expiring@example.com");
    when(userRepository.findAll(any(Example.class))).thenReturn(List.of(withoutTime, expiring));

    task.execute();

    verify(mailMsgEventPublish, times(1))
        .publish(eq(MailType.PASSWORD_SOON_EXPIRED_REMIND), eq("expiring@example.com"), anyMap());
  }
}
