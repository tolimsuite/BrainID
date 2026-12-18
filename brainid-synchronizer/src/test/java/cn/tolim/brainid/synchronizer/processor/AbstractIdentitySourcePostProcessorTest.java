package cn.tolim.brainid.synchronizer.processor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity;
import cn.tolim.brainid.communal.entity.identitysource.config.StrategyConfig;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceProvider;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncHistoryRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncRecordRepository;
import cn.tolim.brainid.communal.storage.Storage;
import cn.tolim.brainid.core.message.mail.MailMsgEventPublish;
import cn.tolim.brainid.identitysource.core.domain.User;
import cn.tolim.brainid.identitysource.core.domain.UserDetail;
import cn.tolim.brainid.support.security.password.PasswordGenerator;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;

class AbstractIdentitySourcePostProcessorTest {

  private final TestProcessor processor = new TestProcessor();

  @Test
  void marksEmailAndPhoneFromTheIdentitySourceAsVerified() {
    User user = user();
    user.setEmail("user@example.com");
    user.setPhone("19144734743");
    user.setPhoneAreaCode("86");

    UserEntity entity = processor.create(user, source());

    assertThat(entity.getEmailVerified()).isTrue();
    assertThat(entity.getPhoneVerified()).isTrue();
  }

  @Test
  void updatingAnImportedUserVerifiesContactFieldsAndClearsRemovedValues() {
    UserEntity entity = new UserEntity();
    entity.setAvatar("existing-avatar");
    entity.setEmail("old@example.com");
    entity.setEmailVerified(false);
    entity.setPhone("13800000000");
    entity.setPhoneVerified(false);
    User user = user();
    user.setEmail("new@example.com");
    user.setPhone("13800000000");
    user.setPhoneAreaCode("86");

    processor.update(user, entity, source());

    assertThat(entity.getEmail()).isEqualTo("new@example.com");
    assertThat(entity.getEmailVerified()).isTrue();
    assertThat(entity.getPhoneVerified()).isTrue();

    user.setEmail(null);
    user.setPhone(null);
    processor.update(user, entity, source());
    assertThat(entity.getEmail()).isNull();
    assertThat(entity.getEmailVerified()).isFalse();
    assertThat(entity.getPhone()).isNull();
    assertThat(entity.getPhoneVerified()).isFalse();
  }

  private User user() {
    User user = new User();
    user.setUserId("feishu-user-id");
    user.setActive(true);
    UserDetail detail = new UserDetail();
    detail.setName("刘城霖");
    detail.setNickName("城霖");
    user.setUserDetail(detail);
    return user;
  }

  private IdentitySourceEntity source() {
    IdentitySourceEntity source = new IdentitySourceEntity();
    source.setId("source-id");
    source.setProvider(IdentitySourceProvider.FEISHU);
    StrategyConfig strategyConfig = new StrategyConfig();
    StrategyConfig.User user = new StrategyConfig.User();
    user.setEnabled(true);
    user.setDefaultPassword("test-password");
    strategyConfig.setUser(user);
    source.setStrategyConfig(strategyConfig);
    return source;
  }

  private static class TestProcessor extends AbstractIdentitySourcePostProcessor {
    TestProcessor() {
      super(
          mock(MailMsgEventPublish.class),
          mock(PasswordEncoder.class),
          mock(PasswordGenerator.class),
          mock(TransactionDefinition.class),
          mock(PlatformTransactionManager.class),
          mock(EntityManager.class),
          mock(IdentitySourceRepository.class),
          mock(IdentitySourceSyncHistoryRepository.class),
          mock(IdentitySourceSyncRecordRepository.class),
          mock(Storage.class));
    }

    UserEntity create(User user, IdentitySourceEntity source) {
      return thirdPartyUserToUserEntity(user, source);
    }

    void update(User user, UserEntity entity, IdentitySourceEntity source) {
      setUpdateUser(user, entity, source);
    }
  }
}
