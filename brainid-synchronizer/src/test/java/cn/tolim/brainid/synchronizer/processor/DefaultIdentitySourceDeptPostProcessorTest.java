package cn.tolim.brainid.synchronizer.processor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity;
import cn.tolim.brainid.communal.entity.identitysource.config.StrategyConfig;
import cn.tolim.brainid.communal.enums.TriggerType;
import cn.tolim.brainid.communal.enums.app.AppPolicySubjectType;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceProvider;
import cn.tolim.brainid.communal.repository.account.OrganizationMemberRepository;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncHistoryRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncRecordRepository;
import cn.tolim.brainid.communal.storage.Storage;
import cn.tolim.brainid.core.message.mail.MailMsgEventPublish;
import cn.tolim.brainid.support.security.password.PasswordGenerator;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;

class DefaultIdentitySourceDeptPostProcessorTest {

  private final OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
  private final OrganizationMemberRepository organizationMemberRepository =
      mock(OrganizationMemberRepository.class);
  private final AppAccessPolicyRepository appAccessPolicyRepository =
      mock(AppAccessPolicyRepository.class);
  private final IdentitySourceRepository identitySourceRepository =
      mock(IdentitySourceRepository.class);
  private final PlatformTransactionManager transactionManager =
      mock(PlatformTransactionManager.class);
  private final TransactionStatus transactionStatus = mock(TransactionStatus.class);

  @Test
  void staleDepartmentCleanupRemovesReferencesBeforeOrganization() {
    IdentitySourceEntity source = source();
    OrganizationEntity root = organization("target-id", "1", true);
    OrganizationEntity stale = organization("stale-id", "stale-external", true);
    when(identitySourceRepository.findById("source-id")).thenReturn(Optional.of(source));
    when(organizationRepository.findById("target-id")).thenReturn(Optional.of(root));
    when(organizationRepository.findByIdentitySourceId("source-id"))
        .thenReturn(List.of(root, stale));
    when(transactionManager.getTransaction(any(TransactionDefinition.class)))
        .thenReturn(transactionStatus);
    DefaultIdentitySourceDeptPostProcessor processor = processor();

    processor.process(
        "batch-id",
        "source-id",
        List.of(),
        LocalDateTime.now(),
        TriggerType.MANUAL);

    verify(organizationMemberRepository).deleteAllByOrgIdIn(List.of("stale-id"));
    verify(appAccessPolicyRepository)
        .deleteAllBySubjectIdInAndSubjectType(
            List.of("stale-id"), AppPolicySubjectType.ORGANIZATION);
    verify(organizationRepository).deleteAllById(List.of("stale-id"));
    verify(transactionManager).commit(transactionStatus);
  }

  private DefaultIdentitySourceDeptPostProcessor processor() {
    return new DefaultIdentitySourceDeptPostProcessor(
        mock(MailMsgEventPublish.class),
        mock(PasswordEncoder.class),
        mock(PasswordGenerator.class),
        mock(TransactionDefinition.class),
        transactionManager,
        mock(EntityManager.class),
        identitySourceRepository,
        organizationRepository,
        organizationMemberRepository,
        appAccessPolicyRepository,
        mock(IdentitySourceSyncHistoryRepository.class),
        mock(IdentitySourceSyncRecordRepository.class),
        mock(Storage.class));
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
    source.setName("DingTalk");
    source.setProvider(IdentitySourceProvider.DINGTALK);
    source.setStrategyConfig(strategyConfig);
    return source;
  }

  private OrganizationEntity organization(String id, String externalId, boolean leaf) {
    OrganizationEntity organization = new OrganizationEntity();
    organization.setId(id);
    organization.setExternalId(externalId);
    organization.setName(externalId);
    organization.setPath("/root/" + id);
    organization.setDisplayPath("/" + externalId);
    organization.setLeaf(leaf);
    return organization;
  }
}
