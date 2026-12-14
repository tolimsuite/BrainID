package cn.tolim.brainid.portal.service.impl;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.communal.repository.account.UserGroupMemberRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import org.junit.jupiter.api.Test;

class UserServiceImplTest {

  private final UserRepository userRepository = mock(UserRepository.class);

  private final UserServiceImpl service =
      new UserServiceImpl(
          userRepository,
          mock(UserGroupMemberRepository.class),
          mock(OrganizationRepository.class),
          mock(AppRepository.class));

  @Test
  void propagatesUserLookupFailures() {
    when(userRepository.findByUsername("alice"))
        .thenThrow(new IllegalStateException("database unavailable"));

    assertThatThrownBy(() -> service.findByUsernameOrPhoneOrEmail("alice"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("database unavailable");
  }
}
