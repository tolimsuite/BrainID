package cn.tolim.brainid.mgt.converter.setting;

import static cn.tolim.brainid.core.setting.PasswordPolicySettingConstants.*;
import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.mgt.pojo.result.setting.PasswordPolicyConfigResult;
import cn.tolim.brainid.mgt.pojo.save.setting.PasswordPolicySaveParam;
import cn.tolim.brainid.support.security.password.enums.PasswordComplexityRule;
import java.util.List;
import org.junit.jupiter.api.Test;

class PasswordPolicyConverterTest {

  private final PasswordPolicyConverter converter = new PasswordPolicyConverter();

  @Test
  void savesEverySubmittedValueEvenWhenItMatchesTheDefault() {
    List<SettingEntity> settings = converter.passwordPolicySaveParamConvertToEntity(defaultParam());

    assertThat(settings)
        .extracting(SettingEntity::getName)
        .containsExactlyInAnyOrderElementsOf(PASSWORD_POLICY_KEYS);
  }

  @Test
  void defaultsRoundTripThroughTheSavedSettings() {
    List<SettingEntity> settings = converter.passwordPolicySaveParamConvertToEntity(defaultParam());

    PasswordPolicyConfigResult result =
        converter.entityConvertToPasswordPolicyConfigResult(settings);

    assertThat(result.getPasswordBiggestLength()).isEqualTo(20);
    assertThat(result.getPasswordLeastLength()).isEqualTo(6);
    assertThat(result.getPasswordComplexity()).isEqualTo(PasswordComplexityRule.NONE);
    assertThat(result.getWeakPasswordCheck()).isFalse();
    assertThat(result.getIncludeAccountCheck()).isFalse();
    assertThat(result.getNotSameChars()).isEqualTo(3);
    assertThat(result.getHistoryPasswordCheck()).isTrue();
    assertThat(result.getHistoryPasswordCheckCount()).isEqualTo(5);
    assertThat(result.getIllegalSequenceCheck()).isFalse();
    assertThat(result.getPasswordValidDays()).isEqualTo(120);
    assertThat(result.getPasswordValidWarnBeforeDays()).isEqualTo(7);
  }

  @Test
  void customWeakPasswordsRoundTripThroughCommaSeparatedStorage() {
    PasswordPolicySaveParam param = new PasswordPolicySaveParam();
    param.setCustomWeakPassword("foo\nbar");

    List<SettingEntity> settings = converter.passwordPolicySaveParamConvertToEntity(param);

    assertThat(settings).hasSize(1);
    assertThat(settings.get(0).getName()).isEqualTo(PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD);
    assertThat(settings.get(0).getValue()).isEqualTo("foo,bar");
    assertThat(converter.entityConvertToPasswordPolicyConfigResult(settings).getCustomWeakPassword())
        .isEqualTo("foo\nbar");
  }

  private PasswordPolicySaveParam defaultParam() {
    PasswordPolicySaveParam param = new PasswordPolicySaveParam();
    param.setPasswordBiggestLength(20);
    param.setPasswordLeastLength(6);
    param.setPasswordComplexity(PasswordComplexityRule.NONE);
    param.setWeakPasswordCheck(false);
    param.setIncludeAccountCheck(false);
    param.setNotSameChars(3);
    param.setHistoryPasswordCheck(true);
    param.setHistoryPasswordCheckCount(5);
    param.setIllegalSequenceCheck(false);
    param.setPasswordValidDays(120);
    param.setPasswordValidWarnBeforeDays(7);
    param.setCustomWeakPassword("");
    return param;
  }
}
