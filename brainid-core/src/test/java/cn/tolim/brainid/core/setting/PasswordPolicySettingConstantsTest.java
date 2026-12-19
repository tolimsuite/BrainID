package cn.tolim.brainid.core.setting;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordPolicySettingConstantsTest {

  @Test
  void policyKeyListCoversEveryDefaultedSetting() {
    assertThat(PasswordPolicySettingConstants.PASSWORD_POLICY_KEYS)
        .containsAll(PasswordPolicySettingConstants.PASSWORD_POLICY_DEFAULT_SETTINGS.keySet())
        .contains(
            PasswordPolicySettingConstants.PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT,
            PasswordPolicySettingConstants.PASSWORD_POLICY_ILLEGAL_SEQUENCE_CHECK);
  }
}
