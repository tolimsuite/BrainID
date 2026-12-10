package cn.tolim.brainid.openapi.converter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.po.UserPO;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.openapi.pojo.result.UserListResult;
import cn.tolim.brainid.openapi.pojo.save.UserCreateParam;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.security.userdetails.DataOrigin;
import cn.tolim.brainid.support.security.userdetails.UserType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.security.crypto.password.PasswordEncoder;

class UserConverterTest {

  private final UserConverter converter = new UserConverter();

  @BeforeEach
  void setUpPasswordEncoder() {
    PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    when(passwordEncoder.encode("secret")).thenReturn("encoded-secret");
    ApplicationContext applicationContext = mock(ApplicationContext.class);
    when(applicationContext.getBean(PasswordEncoder.class)).thenReturn(passwordEncoder);
    ApplicationContextHelp.setApplicationContext(applicationContext);
  }

  @Test
  void mapsCreateParamToUserEntity() {
    UserCreateParam param = new UserCreateParam();
    param.setUsername("alice");
    param.setPassword("secret");
    param.setEmail("alice@example.com");
    param.setPhone("+8613800138000");
    param.setFullName("Alice");
    param.setNickName("alice");

    UserEntity entity = converter.userCreateParamConvertToUserEntity(param);

    assertThat(entity.getUsername()).isEqualTo("alice");
    assertThat(entity.getUserType()).isEqualTo(UserType.USER);
    assertThat(entity.getPassword()).isEqualTo("encoded-secret");
    assertThat(entity.getEmail()).isEqualTo("alice@example.com");
    assertThat(entity.getPhone()).isEqualTo("13800138000");
    assertThat(entity.getPhoneAreaCode()).isEqualTo("86");
    assertThat(entity.getStatus()).isEqualTo(UserStatus.ENABLED);
    assertThat(entity.getDataOrigin()).isEqualTo(DataOrigin.INPUT.getType());
    assertThat(entity.getAvatar()).startsWith("https://");
  }

  @Test
  void mapsUserPoToListResult() {
    UserEntity user = new UserEntity();
    user.setId("user-id");
    UserPO po = new UserPO(user, "/Root/Engineering");
    po.setId("user-id");
    po.setUsername("alice");
    po.setFullName("Alice");
    po.setEmail("alice@example.com");
    po.setPhone("13800138000");
    po.setPhoneAreaCode("86");
    po.setStatus(UserStatus.ENABLED);
    po.setDataOrigin(DataOrigin.INPUT.getType());
    po.setAuthTotal(3L);

    UserListResult result = converter.userPoConvertToUserListResult(po);

    assertThat(result.getId()).isEqualTo("user-id");
    assertThat(result.getUsername()).isEqualTo("alice");
    assertThat(result.getStatus()).isEqualTo(UserStatus.ENABLED.getCode());
    assertThat(result.getDataOrigin()).isEqualTo(DataOrigin.INPUT.getType());
    assertThat(result.getAuthTotal()).isEqualTo(3L);
    assertThat(result.getOrgDisplayPath()).isEqualTo("/Root/Engineering");
  }
}
