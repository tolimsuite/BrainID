package cn.tolim.brainid.core.security.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.core.context.ContextService;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

class UserUnlockTaskTest {

  private final UserRepository userRepository = mock(UserRepository.class);
  private final UserUnlockTask task = new UserUnlockTask(userRepository);

  @Test
  void unlocksExpiredLockedUsersWithOneBulkUpdate() {
    try (MockedStatic<ContextService> context = mockStatic(ContextService.class)) {
      context.when(ContextService::getAutoUnlockTime).thenReturn(10);
      when(userRepository.unlockLockedUsers(
              eq(UserStatus.ENABLED), eq(UserStatus.LOCKED), any(LocalDateTime.class)))
          .thenReturn(2);

      task.execute();

      ArgumentCaptor<LocalDateTime> cutoff = ArgumentCaptor.forClass(LocalDateTime.class);
      verify(userRepository)
          .unlockLockedUsers(
              eq(UserStatus.ENABLED), eq(UserStatus.LOCKED), cutoff.capture());
      assertThat(cutoff.getValue()).isBefore(LocalDateTime.now());
      verify(userRepository, never()).save(any());
    }
  }
}
