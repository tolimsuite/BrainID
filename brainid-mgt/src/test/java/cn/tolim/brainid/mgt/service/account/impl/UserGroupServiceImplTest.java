package cn.tolim.brainid.mgt.service.account.impl;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.communal.entity.account.UserGroupEntity;
import cn.tolim.brainid.communal.repository.account.UserGroupMemberRepository;
import cn.tolim.brainid.communal.repository.account.UserGroupRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.mgt.converter.account.UserGroupConverter;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class UserGroupServiceImplTest {

  private final UserGroupRepository userGroupRepository = mock(UserGroupRepository.class);
  private final UserRepository userRepository = mock(UserRepository.class);
  private final UserGroupServiceImpl service =
      new UserGroupServiceImpl(
          mock(UserGroupConverter.class),
          userGroupRepository,
          mock(UserGroupMemberRepository.class),
          userRepository);

  @AfterEach
  void clearAuditContext() {
    AuditContext.removeAuditContext();
  }

  @Test
  void propagatesUserLookupFailures() {
    UserGroupEntity group = new UserGroupEntity();
    group.setId("group-1");
    group.setName("Operators");
    when(userGroupRepository.findById("group-1")).thenReturn(Optional.of(group));
    when(userRepository.findById("user-1"))
        .thenThrow(new IllegalStateException("database unavailable"));

    assertThatThrownBy(() -> service.addMember("group-1", new String[] {"user-1"}))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("database unavailable");
  }
}
