package cn.tolim.brainid.mgt.service.account.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.OrganizationMemberEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.OrganizationMemberRepository;
import cn.tolim.brainid.communal.repository.account.UserDetailRepository;
import cn.tolim.brainid.communal.repository.account.UserGroupMemberRepository;
import cn.tolim.brainid.communal.repository.account.UserHistoryPasswordRepository;
import cn.tolim.brainid.communal.repository.account.UserIdpRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.core.security.session.SsoSessionManager;
import cn.tolim.brainid.mgt.pojo.update.account.UserMergeParam;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.session.SessionRegistry;

class UserMergeServiceImplTest {

  private final UserRepository userRepository = mock(UserRepository.class);
  private final UserDetailRepository userDetailRepository = mock(UserDetailRepository.class);
  private final OrganizationMemberRepository organizationMemberRepository =
      mock(OrganizationMemberRepository.class);
  private final UserGroupMemberRepository userGroupMemberRepository =
      mock(UserGroupMemberRepository.class);
  private final UserIdpRepository userIdpRepository = mock(UserIdpRepository.class);
  private final AppAccessPolicyRepository appAccessPolicyRepository =
      mock(AppAccessPolicyRepository.class);
  private final AppAccountRepository appAccountRepository = mock(AppAccountRepository.class);
  private final UserHistoryPasswordRepository userHistoryPasswordRepository =
      mock(UserHistoryPasswordRepository.class);
  private final SessionRegistry sessionRegistry = mock(SessionRegistry.class);
  private final SsoSessionManager ssoSessionManager = mock(SsoSessionManager.class);

  private final UserMergeServiceImpl service =
      new UserMergeServiceImpl(
          userRepository,
          userDetailRepository,
          organizationMemberRepository,
          userGroupMemberRepository,
          userIdpRepository,
          appAccessPolicyRepository,
          appAccountRepository,
          userHistoryPasswordRepository,
          sessionRegistry,
          ssoSessionManager);

  @Test
  void mergesSourceIntoAdministratorAndTransfersIdentityAndMemberships() {
    UserEntity source = account("source", "feishu-user", UserType.USER);
    source.setPhone("19144734743");
    source.setPhoneAreaCode("86");
    source.setPhoneVerified(true);
    source.setFullName("刘城霖");
    source.setIdentitySourceId("source-id");
    source.setExternalId("external-user");
    source.setDataOrigin("feishu");
    UserEntity target = account("target", "parsonbyte", UserType.ADMIN);
    target.setEmail("19144734743@example.com");
    when(userRepository.findById("source")).thenReturn(Optional.of(source));
    when(userRepository.findById("target")).thenReturn(Optional.of(target));

    OrganizationMemberEntity duplicate =
        new OrganizationMemberEntity("member-1", "org-1", "source");
    OrganizationMemberEntity additional =
        new OrganizationMemberEntity("member-2", "org-2", "source");
    OrganizationMemberEntity targetExisting =
        new OrganizationMemberEntity("member-3", "org-1", "target");
    when(organizationMemberRepository.findAllByUserId("source"))
        .thenReturn(List.of(duplicate, additional));
    when(organizationMemberRepository.findAllByUserId("target"))
        .thenReturn(List.of(targetExisting));
    when(userGroupMemberRepository.findByUserId("source")).thenReturn(List.of());
    when(userGroupMemberRepository.findByUserId("target")).thenReturn(List.of());
    when(userIdpRepository.findAllByUserId("source")).thenReturn(List.of());
    when(userIdpRepository.findAllByUserId("target")).thenReturn(List.of());
    when(appAccessPolicyRepository.findAllBySubjectIdAndSubjectType(any(), any()))
        .thenReturn(List.of());
    when(appAccountRepository.findAllByUserId(any())).thenReturn(List.of());
    when(userHistoryPasswordRepository.findAllByUserId("source")).thenReturn(List.of());
    when(userDetailRepository.findByUserId(any())).thenReturn(Optional.empty());

    UserMergeParam param = new UserMergeParam();
    param.setSourceUserId("source");
    param.setTargetUserId("target");

    assertThat(service.mergeUser(param)).isTrue();

    assertThat(target.getPhone()).isEqualTo("19144734743");
    assertThat(target.getPhoneAreaCode()).isEqualTo("86");
    assertThat(target.getPhoneVerified()).isTrue();
    assertThat(target.getFullName()).isEqualTo("刘城霖");
    assertThat(target.getIdentitySourceId()).isEqualTo("source-id");
    assertThat(target.getExternalId()).isEqualTo("external-user");
    assertThat(target.getEmail()).isEqualTo("19144734743@example.com");
    assertThat(target.getUserType()).isEqualTo(UserType.ADMIN);

    verify(organizationMemberRepository).delete(duplicate);
    assertThat(additional.getUserId()).isEqualTo("target");
    verify(organizationMemberRepository).save(additional);
    verify(userRepository).deleteById("source");
    verify(userRepository).save(target);
    verify(ssoSessionManager).terminateUserSessions("feishu-user");
    verify(sessionRegistry).getAllSessions("feishu-user", false);
  }

  @Test
  void refusesToMergeAnAccountIntoItself() {
    UserMergeParam param = new UserMergeParam();
    param.setSourceUserId("same");
    param.setTargetUserId("same");

    assertThatThrownBy(() -> service.mergeUser(param)).isInstanceOf(BrainIdException.class);
    verify(userRepository, never()).findById("same");
  }

  @Test
  void refusesToMergeAnAdministratorAsTheSource() {
    UserEntity source = account("source", "admin", UserType.ADMIN);
    UserEntity target = account("target", "user", UserType.USER);
    when(userRepository.findById("source")).thenReturn(Optional.of(source));
    when(userRepository.findById("target")).thenReturn(Optional.of(target));
    UserMergeParam param = new UserMergeParam();
    param.setSourceUserId("source");
    param.setTargetUserId("target");

    assertThatThrownBy(() -> service.mergeUser(param)).isInstanceOf(BrainIdException.class);
    verify(userRepository, never()).deleteById("source");
  }

  private UserEntity account(String id, String username, UserType userType) {
    UserEntity user = new UserEntity();
    user.setId(id);
    user.setUsername(username);
    user.setUserType(userType);
    user.setStatus(UserStatus.ENABLED);
    return user;
  }
}
