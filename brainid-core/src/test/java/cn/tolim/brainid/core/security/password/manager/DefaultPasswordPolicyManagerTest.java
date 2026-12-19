package cn.tolim.brainid.core.security.password.manager;

import static cn.tolim.brainid.core.setting.PasswordPolicySettingConstants.*;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.repository.account.UserHistoryPasswordRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.support.security.password.exception.PasswordInvalidException;
import cn.tolim.brainid.support.security.password.weak.PasswordWeakLib;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class DefaultPasswordPolicyManagerTest {

  private final SettingRepository settingRepository = mock(SettingRepository.class);
  private final UserRepository userRepository = mock(UserRepository.class);
  private final UserHistoryPasswordRepository historyRepository =
      mock(UserHistoryPasswordRepository.class);
  private final PasswordWeakLib weakLib = mock(PasswordWeakLib.class);
  private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
  private final Map<String, String> settings = new HashMap<>();

  @Test
  void accountInfoCheckValidatesANewUserWithoutLookingThemUpById() {
    settings.put(PASSWORD_POLICY_ACCOUNT_CHECK, "true");
    settings.put(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK, "false");
    DefaultPasswordPolicyManager manager = manager();
    UserEntity newUser = new UserEntity();
    newUser.setUsername("alice");
    newUser.setFullName("Alice Doe");

    assertThatThrownBy(() -> manager.validate(newUser, "alice-pass"))
        .isInstanceOf(PasswordInvalidException.class);
    verifyNoInteractions(userRepository);
  }

  @Test
  void accountInfoCheckAllowsANewUserPasswordWithoutUserInfo() {
    settings.put(PASSWORD_POLICY_ACCOUNT_CHECK, "true");
    settings.put(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK, "false");
    DefaultPasswordPolicyManager manager = manager();
    UserEntity newUser = new UserEntity();
    newUser.setUsername("alice");
    newUser.setFullName("Alice Doe");

    assertThatCode(() -> manager.validate(newUser, "k7m2xq9w")).doesNotThrowAnyException();
    verifyNoInteractions(userRepository);
  }

  @Test
  void customWeakPasswordsAreReadFromTheCommaSeparatedSetting() {
    settings.put(PASSWORD_POLICY_WEAK_PASSWORD_CHECK, "true");
    settings.put(PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD, "weak1,weak2");
    settings.put(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK, "false");
    DefaultPasswordPolicyManager manager = manager();
    UserEntity user = new UserEntity();
    user.setId("user-1");

    assertThatThrownBy(() -> manager.validate(user, "weak2"))
        .isInstanceOf(PasswordInvalidException.class);
    assertThatCode(() -> manager.validate(user, "k7m2xq9w")).doesNotThrowAnyException();
  }

  private DefaultPasswordPolicyManager manager() {
    when(settingRepository.findByName(anyString()))
        .thenAnswer(
            invocation -> {
              String name = invocation.getArgument(0);
              String value = settings.get(name);
              return value == null ? null : new SettingEntity().setName(name).setValue(value);
            });
    when(weakLib.getWordList()).thenReturn(List.of());
    return new DefaultPasswordPolicyManager(
        userRepository, historyRepository, settingRepository, weakLib, passwordEncoder);
  }
}
