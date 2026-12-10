package cn.tolim.brainid.mgt.service.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.audit.search.AuditSearchService;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.OrganizationMemberRepository;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.communal.repository.account.UserDetailRepository;
import cn.tolim.brainid.communal.repository.account.UserGroupMemberRepository;
import cn.tolim.brainid.communal.repository.account.UserHistoryPasswordRepository;
import cn.tolim.brainid.communal.repository.account.UserIdpRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.core.message.mail.MailMsgEventPublish;
import cn.tolim.brainid.core.message.sms.SmsMsgEventPublish;
import cn.tolim.brainid.mgt.converter.account.UserConverter;
import cn.tolim.brainid.mgt.service.account.impl.UserServiceImpl;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.security.password.PasswordPolicyManager;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class UserServiceImplTest {

  private final UserRepository userRepository = mock(UserRepository.class);

  private final UserServiceImpl service = createService();

  private UserServiceImpl createService() {
    return new UserServiceImpl(
        mock(UserConverter.class),
        userRepository,
        mock(UserIdpRepository.class),
        mock(AppAccessPolicyRepository.class),
        mock(PasswordEncoder.class),
        mock(OrganizationRepository.class),
        mock(OrganizationMemberRepository.class),
        mock(UserGroupMemberRepository.class),
        mock(UserDetailRepository.class),
        mock(UserHistoryPasswordRepository.class),
        mock(MailMsgEventPublish.class),
        mock(SmsMsgEventPublish.class),
        mock(PasswordPolicyManager.class),
        mock(AuditSearchService.class));
  }

  @Test
  void deletingAUserRefusesAdministratorAccounts() {
    UserEntity admin = account(UserType.ADMIN);
    when(userRepository.findById("account-1")).thenReturn(Optional.of(admin));

    assertThatThrownBy(() -> service.deleteUser("account-1"))
        .isInstanceOf(BrainIdException.class);
    verify(userRepository, never()).deleteById(anyString());
  }

  @Test
  void deletingAUserRemovesRegularAccounts() {
    UserEntity user = account(UserType.USER);
    when(userRepository.findById("account-2")).thenReturn(Optional.of(user));

    assertThat(service.deleteUser("account-2")).isTrue();

    verify(userRepository).deleteById("account-2");
  }

  @Test
  void changingStatusRefusesAdministratorAccounts() {
    UserEntity admin = account(UserType.ADMIN);
    when(userRepository.findById("account-1")).thenReturn(Optional.of(admin));

    assertThatThrownBy(() -> service.changeUserStatus("account-1", UserStatus.DISABLED))
        .isInstanceOf(BrainIdException.class);
  }

  @Test
  void batchDeletingRefusesListsContainingAdministrators() {
    UserEntity admin = account(UserType.ADMIN);
    when(userRepository.findAllById(List.of("account-1")))
        .thenReturn(List.of(admin));

    assertThatThrownBy(() -> service.batchDeleteUser(new String[] {"account-1"}))
        .isInstanceOf(BrainIdException.class);
    verify(userRepository, never()).deleteAllById(any());
  }

  private UserEntity account(UserType userType) {
    UserEntity user = new UserEntity();
    user.setId("account-1");
    user.setUsername("parsonbyte");
    user.setUserType(userType);
    user.setStatus(UserStatus.ENABLED);
    return user;
  }
}
