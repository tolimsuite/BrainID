package cn.tolim.brainid.core.security.password.task.impl;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class PasswordExpireLockTaskTest {

  private final SettingRepository settingRepository = mock(SettingRepository.class);
  private final UserRepository userRepository = mock(UserRepository.class);
  private final PasswordExpireLockTask task =
      new PasswordExpireLockTask(settingRepository, userRepository);

  @Test
  @Timeout(5)
  void finishesWhenCandidatesHaveNotExpiredOrHaveNoRecordedPasswordChange() {
    UserEntity expired =
        new UserEntity()
            .setUsername("expired")
            .setStatus(UserStatus.EXPIRED_LOCKED)
            .setLastUpdatePasswordTime(LocalDateTime.now().minusDays(3650));
    UserEntity notExpired =
        new UserEntity()
            .setUsername("not-expired")
            .setStatus(UserStatus.EXPIRED_LOCKED)
            .setLastUpdatePasswordTime(LocalDateTime.now());
    UserEntity withoutPasswordTime =
        new UserEntity()
            .setUsername("no-time")
            .setStatus(UserStatus.EXPIRED_LOCKED);
    when(userRepository.findAllByStatusIn(any()))
        .thenReturn(List.of(expired, notExpired, withoutPasswordTime));

    task.execute();

    verify(userRepository, times(1)).save(expired);
    verify(userRepository, never()).save(notExpired);
    verify(userRepository, never()).save(withoutPasswordTime);
  }
}
