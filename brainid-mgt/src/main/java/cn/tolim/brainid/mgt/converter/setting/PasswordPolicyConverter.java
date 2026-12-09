package cn.tolim.brainid.mgt.converter.setting;

import static cn.tolim.brainid.core.setting.PasswordPolicySettingConstants.*;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.mgt.pojo.result.setting.PasswordPolicyConfigResult;
import cn.tolim.brainid.mgt.pojo.save.setting.PasswordPolicySaveParam;
import cn.tolim.brainid.support.security.password.enums.PasswordComplexityRule;
import java.util.*;
import java.util.stream.Collectors;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

@Component
public class PasswordPolicyConverter {

  public List<SettingEntity> passwordPolicySaveParamConvertToEntity(PasswordPolicySaveParam param) {
    List<SettingEntity> list = new ArrayList<>();

    if (ObjectUtils.isNotEmpty(param.getPasswordBiggestLength())
        && !StringUtils.equals(
            PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_BIGGEST_LENGTH),
            Integer.toString(param.getPasswordBiggestLength()))) {
      list.add(
          new SettingEntity()
              .setName(PASSWORD_POLICY_BIGGEST_LENGTH)
              .setValue(Integer.toString(param.getPasswordBiggestLength())));
    }

    if (ObjectUtils.isNotEmpty(param.getPasswordLeastLength())
        && !StringUtils.equals(
            PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_LEAST_LENGTH),
            Integer.toString(param.getPasswordLeastLength()))) {
      list.add(
          new SettingEntity()
              .setName(PASSWORD_POLICY_LEAST_LENGTH)
              .setValue(String.valueOf(param.getPasswordLeastLength())));
    }

    if (ObjectUtils.isNotEmpty(param.getPasswordComplexity())
        && !StringUtils.equals(
            PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_COMPLEXITY),
            param.getPasswordComplexity().getCode())) {
      list.add(
          new SettingEntity()
              .setName(PASSWORD_POLICY_COMPLEXITY)
              .setValue(param.getPasswordComplexity().getCode()));
    }

    if (ObjectUtils.isNotEmpty(param.getWeakPasswordCheck())
        && !StringUtils.equals(
            PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_WEAK_PASSWORD_CHECK),
            param.getWeakPasswordCheck().toString().toLowerCase())) {
      list.add(
          new SettingEntity()
              .setName(PASSWORD_POLICY_WEAK_PASSWORD_CHECK)
              .setValue(String.valueOf(param.getWeakPasswordCheck())));
    }

    if (ObjectUtils.isNotEmpty(param.getIncludeAccountCheck())
        && !StringUtils.equals(
            PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_ACCOUNT_CHECK),
            param.getIncludeAccountCheck().toString().toLowerCase())) {
      list.add(
          new SettingEntity()
              .setName(PASSWORD_POLICY_ACCOUNT_CHECK)
              .setValue(String.valueOf(param.getIncludeAccountCheck())));
    }

    if (ObjectUtils.isNotEmpty(param.getNotSameChars())
        && !StringUtils.equals(
            PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_NOT_SAME_CHARS),
            param.getNotSameChars().toString())) {
      list.add(
          new SettingEntity()
              .setName(PASSWORD_POLICY_NOT_SAME_CHARS)
              .setValue(String.valueOf(param.getNotSameChars())));
    }

    if (ObjectUtils.isNotEmpty(param.getHistoryPasswordCheck())
        && !StringUtils.equals(
            PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK),
            param.getHistoryPasswordCheck().toString())) {
      list.add(
          new SettingEntity()
              .setName(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK)
              .setValue(String.valueOf(param.getHistoryPasswordCheck())));
    }

    if (ObjectUtils.isNotEmpty(param.getHistoryPasswordCheckCount())
        && !StringUtils.equals(
            PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT),
            param.getHistoryPasswordCheckCount().toString())) {
      list.add(
          new SettingEntity()
              .setName(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT)
              .setValue(String.valueOf(param.getHistoryPasswordCheckCount())));
    }

    if (ObjectUtils.isNotEmpty(param.getIllegalSequenceCheck())
        && !StringUtils.equals(
            PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_ILLEGAL_SEQUENCE_CHECK),
            param.getIllegalSequenceCheck().toString())) {
      list.add(
          new SettingEntity()
              .setName(PASSWORD_POLICY_ILLEGAL_SEQUENCE_CHECK)
              .setValue(String.valueOf(param.getIllegalSequenceCheck())));
    }

    if (ObjectUtils.isNotEmpty(param.getPasswordValidDays())
        && !StringUtils.equals(
            PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_VALID_DAYS),
            param.getPasswordValidDays().toString())) {
      list.add(
          new SettingEntity()
              .setName(PASSWORD_POLICY_VALID_DAYS)
              .setValue(String.valueOf(param.getPasswordValidDays())));
    }

    if (ObjectUtils.isNotEmpty(param.getPasswordValidWarnBeforeDays())
        && !StringUtils.equals(
            PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS),
            param.getPasswordValidWarnBeforeDays().toString())) {
      list.add(
          new SettingEntity()
              .setName(PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS)
              .setValue(String.valueOf(param.getPasswordValidWarnBeforeDays())));
    }

    if (StringUtils.isNotBlank(param.getCustomWeakPassword())) {
      Set<String> customWeakPasswords =
          new HashSet<>(Arrays.stream(param.getCustomWeakPassword().split("\n")).toList());
      list.add(
          new SettingEntity()
              .setName(PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD)
              .setValue(StringUtils.join(customWeakPasswords.toArray(), ",")));
    }
    return list;
  }

  public PasswordPolicyConfigResult entityConvertToPasswordPolicyConfigResult(
      List<SettingEntity> list) {
    Map<String, String> map =
        list.stream()
            .collect(
                Collectors.toMap(
                    SettingEntity::getName, SettingEntity::getValue, (key1, key2) -> key2));
    PasswordPolicyConfigResult result = new PasswordPolicyConfigResult();

    result.setPasswordBiggestLength(
        map.containsKey(PASSWORD_POLICY_BIGGEST_LENGTH)
            ? Integer.valueOf(map.get(PASSWORD_POLICY_BIGGEST_LENGTH))
            : Integer.valueOf(
                PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_BIGGEST_LENGTH)));

    result.setPasswordLeastLength(
        map.containsKey(PASSWORD_POLICY_LEAST_LENGTH)
            ? Integer.valueOf(map.get(PASSWORD_POLICY_LEAST_LENGTH))
            : Integer.valueOf(PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_LEAST_LENGTH)));

    result.setPasswordComplexity(
        map.containsKey(PASSWORD_POLICY_COMPLEXITY)
            ? PasswordComplexityRule.getType(map.get(PASSWORD_POLICY_COMPLEXITY))
            : PasswordComplexityRule.getType(
                PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_COMPLEXITY)));

    result.setWeakPasswordCheck(
        map.containsKey(PASSWORD_POLICY_WEAK_PASSWORD_CHECK)
            ? Boolean.valueOf(map.get(PASSWORD_POLICY_WEAK_PASSWORD_CHECK))
            : Boolean.valueOf(
                PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_WEAK_PASSWORD_CHECK)));

    result.setCustomWeakPassword(
        map.containsKey(PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD)
            ? StringUtils.join(map.get(PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD).split(","), "\n")
            : String.valueOf(
                PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD)));

    result.setIncludeAccountCheck(
        map.containsKey(PASSWORD_POLICY_ACCOUNT_CHECK)
            ? Boolean.valueOf(map.get(PASSWORD_POLICY_ACCOUNT_CHECK))
            : Boolean.valueOf(PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_ACCOUNT_CHECK)));

    result.setNotSameChars(
        map.containsKey(PASSWORD_POLICY_NOT_SAME_CHARS)
            ? Integer.valueOf(map.get(PASSWORD_POLICY_NOT_SAME_CHARS))
            : Integer.valueOf(
                PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_NOT_SAME_CHARS)));

    result.setHistoryPasswordCheck(
        map.containsKey(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK)
            ? Boolean.valueOf(map.get(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK))
            : Boolean.valueOf(
                PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK)));

    result.setHistoryPasswordCheckCount(
        map.containsKey(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT)
            ? Integer.valueOf(map.get(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT))
            : Integer.valueOf(
                PASSWORD_POLICY_DEFAULT_SETTINGS.get(
                    PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT)));

    result.setIllegalSequenceCheck(
        map.containsKey(PASSWORD_POLICY_ILLEGAL_SEQUENCE_CHECK)
            ? Boolean.valueOf(map.get(PASSWORD_POLICY_ILLEGAL_SEQUENCE_CHECK))
            : Boolean.valueOf(
                PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_ILLEGAL_SEQUENCE_CHECK)));

    result.setPasswordValidDays(
        map.containsKey(PASSWORD_POLICY_VALID_DAYS)
            ? Integer.valueOf(map.get(PASSWORD_POLICY_VALID_DAYS))
            : Integer.valueOf(PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_VALID_DAYS)));

    result.setPasswordValidWarnBeforeDays(
        map.containsKey(PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS)
            ? Integer.valueOf(map.get(PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS))
            : Integer.valueOf(
                PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS)));
    return result;
  }
}
