package cn.tolim.brainid.core.security.password.task.impl;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class PasswordExpireLockTaskTest {

  private final SettingRepository settingRepository = mock(SettingRepository.class);
  private final UserRepository userRepository = mock(UserRepository.class);
  private final PasswordExpireLockTask task =
      new PasswordExpireLockTask(settingRepository, userRepository);

  @Test
  @Timeout(5)
  void locksExpiredPasswordsWithOneDatabaseUpdate() {
    task.execute();

    verify(userRepository)
        .lockPasswordExpiredUsers(
            eq(UserStatus.EXPIRED_LOCKED),
            eq(UserStatus.PASSWORD_EXPIRED_LOCKED),
            any(LocalDateTime.class));
    verify(userRepository, never()).save(any());
  }
}
