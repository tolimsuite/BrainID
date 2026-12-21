package cn.tolim.brainid.synchronizer.processor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.entity.account.OrganizationMemberEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity;
import cn.tolim.brainid.communal.entity.identitysource.config.StrategyConfig;
import cn.tolim.brainid.communal.enums.TriggerType;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceProvider;
import cn.tolim.brainid.communal.repository.account.OrganizationMemberRepository;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.communal.repository.account.UserDetailRepository;
import cn.tolim.brainid.communal.repository.account.UserGroupMemberRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncHistoryRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncRecordRepository;
import cn.tolim.brainid.communal.storage.Storage;
import cn.tolim.brainid.core.message.mail.MailMsgEventPublish;
import cn.tolim.brainid.core.security.session.SsoSessionManager;
import cn.tolim.brainid.support.security.password.PasswordGenerator;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;

class DefaultIdentitySourceUserPostProcessorTest {

  private final UserRepository userRepository = mock(UserRepository.class);
  private final OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
  private final OrganizationMemberRepository organizationMemberRepository =
      mock(OrganizationMemberRepository.class);
  private final IdentitySourceRepository identitySourceRepository =
      mock(IdentitySourceRepository.class);
  private final PlatformTransactionManager transactionManager =
      mock(PlatformTransactionManager.class);
  private final TransactionStatus transactionStatus = mock(TransactionStatus.class);
  private final SessionRegistry sessionRegistry = mock(SessionRegistry.class);
  private final SsoSessionManager ssoSessionManager = mock(SsoSessionManager.class);

  @Test
  void existingTargetOrganizationIsNotAddedTwice() {
    IdentitySourceEntity source = source();
    OrganizationEntity root = organization("target-id", "1");
    when(identitySourceRepository.findById("source-id")).thenReturn(Optional.of(source));
    when(organizationRepository.findById("target-id")).thenReturn(Optional.of(root));
    when(organizationRepository.findByIdentitySourceId("source-id")).thenReturn(List.of(root));
    when(userRepository.findAllByIdentitySourceId("source-id")).thenReturn(List.of());
    when(userRepository.findAllByOrgIdNotExistAndIdentitySourceId("source-id"))
        .thenReturn(List.of());
    when(transactionManager.getTransaction(any(TransactionDefinition.class)))
        .thenReturn(transactionStatus);

    processor()
        .process(
            "batch-id",
            "source-id",
            List.of(),
            LocalDateTime.now(),
            TriggerType.MANUAL);

    verify(transactionManager).commit(transactionStatus);
  }

  @Test
  void deletingAUserMissingUpstreamTerminatesTheirSessions() {
    IdentitySourceEntity source = source();
    OrganizationEntity root = organization("target-id", "1");
    UserEntity user = new UserEntity();
    user.setId("user-id");
    user.setUsername("alice");
    user.setExternalId("external-user");
    when(identitySourceRepository.findById("source-id")).thenReturn(Optional.of(source));
    when(organizationRepository.findById("target-id")).thenReturn(Optional.of(root));
    when(organizationRepository.findByIdentitySourceId("source-id")).thenReturn(List.of(root));
    when(userRepository.findAllByIdentitySourceId("source-id")).thenReturn(List.of(user));
    when(userRepository.findAllByOrgIdNotExistAndIdentitySourceId("source-id"))
        .thenReturn(List.of(user));
    when(transactionManager.getTransaction(any(TransactionDefinition.class)))
        .thenReturn(transactionStatus);

    processor()
        .process(
            "batch-id",
            "source-id",
            List.of(),
            LocalDateTime.now(),
            TriggerType.MANUAL);

    verify(userRepository).deleteAllById(List.of("user-id"));
    verify(ssoSessionManager).terminateUserSessions("alice");
    verify(sessionRegistry).getAllSessions("alice", false);
  }

  @Test
  void membershipsOutsideTheIdentitySourceAreIgnored() {
    IdentitySourceEntity source = source();
    OrganizationEntity root = organization("target-id", "1");
    UserEntity user = new UserEntity();
    user.setId("user-id");
    user.setExternalId("external-user");
    user.setUsername("external-user");
    OrganizationMemberEntity foreignMembership = new OrganizationMemberEntity();
    foreignMembership.setUserId("user-id");
    foreignMembership.setOrgId("manual-organization");
    when(identitySourceRepository.findById("source-id")).thenReturn(Optional.of(source));
    when(organizationRepository.findById("target-id")).thenReturn(Optional.of(root));
    when(organizationRepository.findByIdentitySourceId("source-id")).thenReturn(List.of(root));
    when(userRepository.findAllByIdentitySourceId("source-id")).thenReturn(List.of(user));
    when(organizationMemberRepository.findAllByUserId("user-id"))
        .thenReturn(List.of(foreignMembership));
    when(userRepository.findAllByOrgIdNotExistAndIdentitySourceId("source-id"))
        .thenReturn(List.of());
    when(transactionManager.getTransaction(any(TransactionDefinition.class)))
        .thenReturn(transactionStatus);

    processor()
        .process(
            "batch-id",
            "source-id",
            List.of(),
            LocalDateTime.now(),
            TriggerType.MANUAL);

    verify(transactionManager).commit(transactionStatus);
  }

  private DefaultIdentitySourceUserPostProcessor processor() {
    return new DefaultIdentitySourceUserPostProcessor(
        mock(MailMsgEventPublish.class),
        mock(TransactionDefinition.class),
        transactionManager,
        mock(EntityManager.class),
        identitySourceRepository,
        mock(IdentitySourceSyncHistoryRepository.class),
        mock(IdentitySourceSyncRecordRepository.class),
        mock(PasswordEncoder.class),
        mock(PasswordGenerator.class),
        userRepository,
        mock(UserDetailRepository.class),
        organizationMemberRepository,
        mock(UserGroupMemberRepository.class),
        organizationRepository,
        mock(Storage.class),
        provider(sessionRegistry),
        provider(ssoSessionManager));
  }

  @SuppressWarnings("unchecked")
  private static <T> ObjectProvider<T> provider(T value) {
    ObjectProvider<T> provider = mock(ObjectProvider.class);
    when(provider.getIfAvailable()).thenReturn(value);
    return provider;
  }

  private IdentitySourceEntity source() {
    StrategyConfig strategyConfig = new StrategyConfig();
    StrategyConfig.Organization organization = new StrategyConfig.Organization();
    organization.setTargetId("target-id");
    StrategyConfig.User user = new StrategyConfig.User();
    user.setEnabled(true);
    user.setEmailNotify(false);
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
    organization.setLeaf(true);
    return organization;
  }
}
