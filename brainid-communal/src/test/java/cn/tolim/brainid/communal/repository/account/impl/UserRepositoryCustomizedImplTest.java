package cn.tolim.brainid.communal.repository.account.impl;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.UserStatus;
import jakarta.persistence.EntityManager;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;

class UserRepositoryCustomizedImplTest {

  private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
  private final UserRepositoryCustomizedImpl repository =
      new UserRepositoryCustomizedImpl(jdbcTemplate, mock(EntityManager.class));

  @Test
  void batchUpdateWritesNullExpireDate() throws SQLException {
    UserEntity user = user();

    repository.batchUpdate(List.of(user));

    PreparedStatement statement = invokeCapturedSetter();
    verify(statement).setDate(10, null);
    verify(statement).setString(26, "user-1");
  }

  @Test
  void batchUpdateWritesExpireDateWhenPresent() throws SQLException {
    UserEntity user = user();
    user.setExpireDate(LocalDate.of(2116, 12, 31));

    repository.batchUpdate(List.of(user));

    PreparedStatement statement = invokeCapturedSetter();
    verify(statement).setDate(10, Date.valueOf(LocalDate.of(2116, 12, 31)));
  }

  @Test
  void batchSaveWritesNullExpireDate() throws SQLException {
    UserEntity user = user();

    repository.batchSave(List.of(user));

    PreparedStatement statement = invokeCapturedSetter();
    verify(statement).setDate(11, null);
  }

  private PreparedStatement invokeCapturedSetter() throws SQLException {
    ArgumentCaptor<BatchPreparedStatementSetter> setterCaptor =
        ArgumentCaptor.forClass(BatchPreparedStatementSetter.class);
    verify(jdbcTemplate).batchUpdate(anyString(), setterCaptor.capture());
    PreparedStatement statement = mock(PreparedStatement.class);
    setterCaptor.getValue().setValues(statement, 0);
    return statement;
  }

  private static UserEntity user() {
    UserEntity user = new UserEntity();
    user.setId("user-1");
    user.setUsername("alice");
    user.setPassword("encoded-password");
    user.setEmail("alice@example.com");
    user.setPhone("13800138000");
    user.setPhoneAreaCode("86");
    user.setFullName("Alice");
    user.setNickName("alice");
    user.setAvatar("https://example.com/avatar.png");
    user.setExternalId("external-1");
    user.setStatus(UserStatus.ENABLED);
    user.setEmailVerified(true);
    user.setPhoneVerified(true);
    user.setAuthTotal(0L);
    user.setDataOrigin("feishu");
    user.setIdentitySourceId("source-1");
    user.setCreateBy("SYSTEM");
    user.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
    user.setUpdateBy("SYSTEM");
    user.setUpdateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
    return user;
  }
}
