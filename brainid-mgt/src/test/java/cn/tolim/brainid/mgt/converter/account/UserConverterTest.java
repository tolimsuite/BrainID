package cn.tolim.brainid.mgt.converter.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.UserDetailEntity;
import cn.tolim.brainid.communal.entity.account.po.UserPO;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.mgt.pojo.result.account.UserListResult;
import cn.tolim.brainid.mgt.pojo.save.account.UserCreateParam;
import cn.tolim.brainid.mgt.pojo.update.account.UserUpdateParam;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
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
    param.setFullName("Alice");
    param.setNickName("alice");

    UserEntity entity = converter.userCreateParamConvertToUserEntity(param);

    assertThat(entity.getUserType()).isEqualTo(UserType.USER);
    assertThat(entity.getUsername()).isEqualTo("alice");
    assertThat(entity.getPassword()).isEqualTo("encoded-secret");
    assertThat(entity.getStatus()).isEqualTo(UserStatus.ENABLED);
  }

  @Test
  void mapsUserPoUserTypeToListResult() {
    UserEntity user = new UserEntity();
    user.setId("user-1");
    user.setUsername("alice");
    user.setStatus(UserStatus.ENABLED);
    user.setUserType(UserType.ADMIN);
    UserPO po = new UserPO(user, "/BrainID");

    UserListResult result = converter.userPoConvertToUserListResult(po);

    assertThat(result.getUserType()).isEqualTo(UserType.ADMIN.getType());
  }

  @Test
  void mapsIdCardAndAddressOnUserUpdate() {
    UserUpdateParam param = new UserUpdateParam();
    param.setId("user-1");
    param.setIdCard("370000199001011234");
    param.setAddress("Jinan");

    UserDetailEntity detail = converter.userUpdateParamConvertToUserDetailsEntity(param);

    assertThat(detail.getUserId()).isEqualTo("user-1");
    assertThat(detail.getIdCard()).isEqualTo("370000199001011234");
    assertThat(detail.getAddress()).isEqualTo("Jinan");
  }
}
