package cn.tolim.brainid.synchronizer.processor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity;
import cn.tolim.brainid.communal.entity.identitysource.config.StrategyConfig;
import cn.tolim.brainid.communal.enums.app.AppPolicySubjectType;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceProvider;
import cn.tolim.brainid.communal.repository.account.OrganizationMemberRepository;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.communal.repository.account.UserDetailRepository;
import cn.tolim.brainid.communal.repository.account.UserGroupMemberRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceEventRecordRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncHistoryRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncRecordRepository;
import cn.tolim.brainid.communal.storage.Storage;
import cn.tolim.brainid.core.message.mail.MailMsgEventPublish;
import cn.tolim.brainid.core.security.session.SsoSessionManager;
import cn.tolim.brainid.identitysource.core.domain.Dept;
import cn.tolim.brainid.identitysource.core.domain.User;
import cn.tolim.brainid.identitysource.core.domain.UserDetail;
import cn.tolim.brainid.support.security.password.PasswordGenerator;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;

class DefaultIdentitySourceEventPostProcessorTest {

  private final UserRepository userRepository = mock(UserRepository.class);
  private final OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
  private final OrganizationMemberRepository organizationMemberRepository =
      mock(OrganizationMemberRepository.class);
  private final AppAccessPolicyRepository appAccessPolicyRepository =
      mock(AppAccessPolicyRepository.class);
  private final IdentitySourceEventRecordRepository eventRecordRepository =
      mock(IdentitySourceEventRecordRepository.class);
  private final UserDetailRepository userDetailRepository = mock(UserDetailRepository.class);
  private final UserGroupMemberRepository userGroupMemberRepository =
      mock(UserGroupMemberRepository.class);
  private final SessionRegistry sessionRegistry = mock(SessionRegistry.class);
  private final SsoSessionManager ssoSessionManager = mock(SsoSessionManager.class);

  private final DefaultIdentitySourceEventPostProcessor processor =
      new DefaultIdentitySourceEventPostProcessor(
          mock(MailMsgEventPublish.class),
          mock(PasswordEncoder.class),
          mock(PasswordGenerator.class),
          mock(TransactionDefinition.class),
          mock(PlatformTransactionManager.class),
          mock(EntityManager.class),
          mock(IdentitySourceRepository.class),
          mock(IdentitySourceSyncHistoryRepository.class),
          mock(IdentitySourceSyncRecordRepository.class),
          userRepository,
          organizationRepository,
          organizationMemberRepository,
          appAccessPolicyRepository,
          eventRecordRepository,
          mock(Storage.class),
          userDetailRepository,
          userGroupMemberRepository,
          provider(sessionRegistry),
          provider(ssoSessionManager));

  @SuppressWarnings("unchecked")
  private static <T> ObjectProvider<T> provider(T value) {
    ObjectProvider<T> provider = mock(ObjectProvider.class);
    when(provider.getIfAvailable()).thenReturn(value);
    return provider;
  }

  @Test
  void leaveOnlyDeletesUsersFromTheEventIdentitySource() {
    IdentitySourceEntity source = source();
    UserEntity sourceUser = new UserEntity();
    sourceUser.setId("source-user");
    sourceUser.setExternalId("shared-external-id");
    when(userRepository.findByIdentitySourceIdAndExternalIdIn(
            "source-id", List.of("shared-external-id")))
        .thenReturn(List.of(sourceUser));

    processor.leaveUsers(
        List.of("shared-external-id"), LocalDateTime.now(), source);

    verify(userRepository).findByIdentitySourceIdAndExternalIdIn(
        "source-id", List.of("shared-external-id"));
    verify(userRepository, never()).findByExternalIdIn(any());
    verify(userRepository).deleteAllById(List.of("source-user"));
  }

  @Test
  void leaveTerminatesSessionsOfDeletedUsers() {
    IdentitySourceEntity source = source();
    UserEntity sourceUser = new UserEntity();
    sourceUser.setId("source-user");
    sourceUser.setUsername("alice");
    sourceUser.setExternalId("shared-external-id");
    when(userRepository.findByIdentitySourceIdAndExternalIdIn(
            "source-id", List.of("shared-external-id")))
        .thenReturn(List.of(sourceUser));

    processor.leaveUsers(List.of("shared-external-id"), LocalDateTime.now(), source);

    verify(ssoSessionManager).terminateUserSessions("alice");
    verify(sessionRegistry).getAllSessions("alice", false);
  }

  @Test
  void departmentCreationResolvesParentWithinTheSameIdentitySource() {
    IdentitySourceEntity source = source();
    OrganizationEntity parent = organization("parent-id", "parent-external");
    when(organizationRepository.findByIdentitySourceIdAndExternalId(
            "source-id", "parent-external"))
        .thenReturn(Optional.of(parent));
    Dept dept = new Dept();
    dept.setDeptId("child-external");
    dept.setParentId("parent-external");
    dept.setName("Child");
    dept.setOrder(1L);
    dept.setChildren(List.of());

    processor.createOrganizations(List.of(dept), LocalDateTime.now(), source);

    verify(organizationRepository)
        .findByIdentitySourceIdAndExternalId("source-id", "parent-external");
    verify(organizationRepository, never()).findByExternalId("parent-external");
  }

  @Test
  void conflictingEmailLeavesTheManagedUserUntouched() {
    IdentitySourceEntity source = source();
    UserEntity current = new UserEntity();
    current.setId("user-1");
    current.setUsername("external-1");
    current.setExternalId("external-1");
    current.setIdentitySourceId("source-id");
    current.setEmail("old@example.com");
    current.setStatus(cn.tolim.brainid.communal.enums.UserStatus.ENABLED);
    UserEntity other = new UserEntity();
    other.setId("other-user");
    other.setExternalId("other-external");
    other.setEmail("new@example.com");
    User thirdParty = new User();
    thirdParty.setUserId("external-1");
    thirdParty.setEmail("new@example.com");
    thirdParty.setDeptIdList(List.of());
    thirdParty.setActive(true);
    UserDetail detail = new UserDetail();
    detail.setName("Updated Name");
    detail.setNickName("updated");
    thirdParty.setUserDetail(detail);
    when(userRepository.findByIdentitySourceIdAndExternalId("source-id", "external-1"))
        .thenReturn(Optional.of(current));
    when(userRepository.findAllByEmailIn(any())).thenReturn(List.of(other));
    when(organizationRepository.findByIdentitySourceIdAndIdIn(any(), any()))
        .thenReturn(List.of());
    when(organizationRepository.findByIdentitySourceIdAndExternalIdIn(any(), any()))
        .thenReturn(List.of());

    processor.modifyUsers(List.of(thirdParty), LocalDateTime.now(), source);

    ArgumentCaptor<List<UserEntity>> updated = ArgumentCaptor.forClass(List.class);
    verify(userRepository).batchUpdate(updated.capture());
    assertThat(updated.getValue()).isEmpty();
    assertThat(current.getEmail()).isEqualTo("old@example.com");
    assertThat(current.getFullName()).isNotEqualTo("Updated Name");
  }

  @Test
  void departmentRemovalCleansMembershipsAndAccessPolicies() {
    IdentitySourceEntity source = source();
    OrganizationEntity organization = organization("organization-id", "department-external");
    when(organizationRepository.findByIdentitySourceIdAndExternalIdIn(
            "source-id", List.of("department-external")))
        .thenReturn(List.of(organization));
    Set<String> organizationIds = Set.of("organization-id");

    processor.removeOrganizations(
        List.of("department-external"), LocalDateTime.now(), source);

    verify(organizationMemberRepository).deleteAllByOrgIdIn(organizationIds);
    verify(appAccessPolicyRepository)
        .deleteAllBySubjectIdInAndSubjectType(
            organizationIds, AppPolicySubjectType.ORGANIZATION);
    verify(organizationRepository).deleteAllById(organizationIds);
  }

  private IdentitySourceEntity source() {
    StrategyConfig strategyConfig = new StrategyConfig();
    StrategyConfig.Organization organization = new StrategyConfig.Organization();
    organization.setTargetId("target-id");
    StrategyConfig.User user = new StrategyConfig.User();
    user.setEnabled(true);
    strategyConfig.setOrganization(organization);
    strategyConfig.setUser(user);
    IdentitySourceEntity source = new IdentitySourceEntity();
    source.setId("source-id");
    source.setProvider(IdentitySourceProvider.DINGTALK);
    source.setStrategyConfig(strategyConfig);
    return source;
  }

  private OrganizationEntity organization(String id, String externalId) {
    OrganizationEntity organization = new OrganizationEntity();
    organization.setId(id);
    organization.setExternalId(externalId);
    organization.setName(externalId);
    organization.setPath("/root/" + id);
    organization.setDisplayPath("/" + externalId);
    organization.setLeaf(false);
    return organization;
  }
}
