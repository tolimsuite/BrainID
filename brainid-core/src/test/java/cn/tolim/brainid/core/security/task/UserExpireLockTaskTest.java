package cn.tolim.brainid.core.security.task;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import org.junit.jupiter.api.Test;

class UserExpireLockTaskTest {

  private final UserRepository userRepository = mock(UserRepository.class);
  private final UserExpireLockTask task = new UserExpireLockTask(userRepository);

  @Test
  void locksExpiredUsersWithOneBulkUpdate() {
    task.execute();

    verify(userRepository).lockExpiredUsers(UserStatus.EXPIRED_LOCKED);
  }
}
