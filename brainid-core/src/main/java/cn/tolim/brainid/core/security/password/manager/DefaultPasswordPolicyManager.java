package cn.tolim.brainid.core.security.password.manager;

import static cn.tolim.brainid.core.setting.PasswordPolicySettingConstants.*;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.UserHistoryPasswordEntity;
import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.repository.account.UserHistoryPasswordRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.core.setting.PasswordPolicySettingConstants;
import cn.tolim.brainid.support.security.password.PasswordPolicyManager;
import cn.tolim.brainid.support.security.password.PasswordValidator;
import cn.tolim.brainid.support.security.password.enums.PasswordComplexityRule;
import cn.tolim.brainid.support.security.password.validator.*;
import cn.tolim.brainid.support.security.password.weak.PasswordWeakLib;
import java.util.*;
import org.jspecify.annotations.NonNull;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;

public class DefaultPasswordPolicyManager implements PasswordPolicyManager {

  public DefaultPasswordPolicyManager(
      UserRepository userRepository,
      UserHistoryPasswordRepository userHistoryPasswordRepository,
      SettingRepository settingRepository,
      PasswordWeakLib passwordWeakLib,
      PasswordEncoder passwordEncoder) {
    this.userHistoryPasswordRepository = userHistoryPasswordRepository;
    this.userRepository = userRepository;
    this.settingRepository = settingRepository;
    this.passwordWeakLib = passwordWeakLib;
    this.passwordEncoder = passwordEncoder;

    providers =
        List.of(
            getPasswordIllegalSequenceValidator(),
            getPasswordContinuousSameCharValidator(),
            getPasswordLengthValidator(),
            getPasswordComplexityRuleValidator(),
            getWeakPasswordValidator());
  }

  @Override
  public void validate(@NonNull Object principal, String password) {
    if (principal instanceof UserEntity user) {
      String userId = user.getId();
      List<PasswordValidator> validators = new ArrayList<>(providers);

      validators.add(getPasswordIncludeUserInfoValidator(user));
      if (userId != null && !userId.isBlank()) {
        validators.add(getHistoryPasswordValidator(userId));
      }

      validators.forEach(passwordValidator -> passwordValidator.validate(password));
    }
  }

  private PasswordIncludeUserInfoValidator getPasswordIncludeUserInfoValidator(String userId) {
    if (isAccountInfoCheckEnabled()) {
      Optional<UserEntity> optionalUser = userRepository.findById(userId);
      if (optionalUser.isPresent()) {

        UserEntity user = optionalUser.get();
        return new PasswordIncludeUserInfoValidator(
            user.getFullName(),
            user.getNickName(),
            user.getUsername(),
            user.getPhone(),
            user.getEmail());
      }
    }
    return new PasswordIncludeUserInfoValidator(false);
  }

  private PasswordIncludeUserInfoValidator getPasswordIncludeUserInfoValidator(UserEntity user) {
    if (isAccountInfoCheckEnabled()) {
      return new PasswordIncludeUserInfoValidator(
          user.getFullName(),
          user.getNickName(),
          user.getUsername(),
          user.getPhone(),
          user.getEmail());
    }
    return new PasswordIncludeUserInfoValidator(false);
  }

  private boolean isAccountInfoCheckEnabled() {
    SettingEntity setting =
        settingRepository.findByName(PasswordPolicySettingConstants.PASSWORD_POLICY_ACCOUNT_CHECK);
    return Objects.isNull(setting)
        ? Boolean.parseBoolean(
            PasswordPolicySettingConstants.PASSWORD_POLICY_DEFAULT_SETTINGS.get(
                PasswordPolicySettingConstants.PASSWORD_POLICY_ACCOUNT_CHECK))
        : Boolean.parseBoolean(setting.getValue());
  }

  private HistoryPasswordValidator getHistoryPasswordValidator(String userId) {
    SettingEntity historyCipherCheck =
        settingRepository.findByName(
            PasswordPolicySettingConstants.PASSWORD_POLICY_HISTORY_PASSWORD_CHECK);
    boolean enabled =
        Objects.isNull(historyCipherCheck)
            ? Boolean.parseBoolean(
                PasswordPolicySettingConstants.PASSWORD_POLICY_DEFAULT_SETTINGS.get(
                    PASSWORD_POLICY_HISTORY_PASSWORD_CHECK))
            : Boolean.parseBoolean(historyCipherCheck.getValue());
    if (enabled) {
      SettingEntity historyCipherCheckCount =
          settingRepository.findByName(
              PasswordPolicySettingConstants.PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT);
      Integer count =
          Objects.isNull(historyCipherCheckCount)
              ? Integer.valueOf(
                  PasswordPolicySettingConstants.PASSWORD_POLICY_DEFAULT_SETTINGS.get(
                      PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT))
              : Integer.valueOf(historyCipherCheckCount.getValue());
      Page<UserHistoryPasswordEntity> entities =
          userHistoryPasswordRepository.findAll(
              Example.of(new UserHistoryPasswordEntity().setUserId(userId)),
              PageRequest.of(0, count, Sort.by(Sort.Direction.DESC, LAST_MODIFIED_TIME)));

      return new HistoryPasswordValidator(
          entities.getContent().stream().map(UserHistoryPasswordEntity::getPassword).toList(),
          passwordEncoder);
    }
    return new HistoryPasswordValidator(false);
  }

  private PasswordLengthValidator getPasswordLengthValidator() {

    SettingEntity leastLengthEntity =
        settingRepository.findByName(PasswordPolicySettingConstants.PASSWORD_POLICY_LEAST_LENGTH);
    Integer leastLength =
        Objects.isNull(leastLengthEntity)
            ? Integer.valueOf(
                PasswordPolicySettingConstants.PASSWORD_POLICY_DEFAULT_SETTINGS.get(
                    PASSWORD_POLICY_LEAST_LENGTH))
            : Integer.valueOf(leastLengthEntity.getValue());

    SettingEntity biggestLengthEntity =
        settingRepository.findByName(PasswordPolicySettingConstants.PASSWORD_POLICY_BIGGEST_LENGTH);
    Integer biggestLength =
        Objects.isNull(biggestLengthEntity)
            ? Integer.valueOf(
                PasswordPolicySettingConstants.PASSWORD_POLICY_DEFAULT_SETTINGS.get(
                    PASSWORD_POLICY_BIGGEST_LENGTH))
            : Integer.valueOf(biggestLengthEntity.getValue());
    return new PasswordLengthValidator(leastLength, biggestLength);
  }

  private PasswordComplexityRuleValidator getPasswordComplexityRuleValidator() {
    SettingEntity setting = settingRepository.findByName(PASSWORD_POLICY_COMPLEXITY);
    String complexityRule =
        Objects.isNull(setting)
            ? PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_COMPLEXITY)
            : setting.getValue();
    PasswordComplexityRule rule = PasswordComplexityRule.getType(complexityRule);
    return new PasswordComplexityRuleValidator(rule);
  }

  private WeakPasswordValidator getWeakPasswordValidator() {
    SettingEntity setting =
        settingRepository.findByName(
            PasswordPolicySettingConstants.PASSWORD_POLICY_WEAK_PASSWORD_CHECK);
    String enable =
        Objects.isNull(setting)
            ? PasswordPolicySettingConstants.PASSWORD_POLICY_DEFAULT_SETTINGS.get(
                PASSWORD_POLICY_WEAK_PASSWORD_CHECK)
            : setting.getValue();
    if (Boolean.parseBoolean(enable)) {
      ArrayList<String> list = new ArrayList<>();

      SettingEntity customWeakCipher =
          settingRepository.findByName(PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD);
      if (!Objects.isNull(customWeakCipher)) {
        list.addAll(Arrays.asList(customWeakCipher.getValue().split(",")));
      }

      list.addAll(passwordWeakLib.getWordList());

      return new WeakPasswordValidator(list);
    }
    return new WeakPasswordValidator(false);
  }

  @Override
  public void validate(@NonNull String userId, String password) {
    List<PasswordValidator> validators = new ArrayList<>(providers);

    validators.add(getPasswordIncludeUserInfoValidator(userId));
    validators.add(getHistoryPasswordValidator(userId));

    validators.forEach(passwordValidator -> passwordValidator.validate(password));
  }

  private PasswordContinuousSameCharValidator getPasswordContinuousSameCharValidator() {
    SettingEntity setting = settingRepository.findByName(PASSWORD_POLICY_NOT_SAME_CHARS);
    String rule =
        Objects.isNull(setting)
            ? PasswordPolicySettingConstants.PASSWORD_POLICY_DEFAULT_SETTINGS.get(
                PASSWORD_POLICY_NOT_SAME_CHARS)
            : setting.getValue();
    return new PasswordContinuousSameCharValidator(Integer.valueOf(rule));
  }

  private PasswordIllegalSequenceValidator getPasswordIllegalSequenceValidator() {
    SettingEntity setting = settingRepository.findByName(PASSWORD_POLICY_ILLEGAL_SEQUENCE_CHECK);
    String enable =
        Objects.isNull(setting)
            ? PASSWORD_POLICY_DEFAULT_SETTINGS.get(PASSWORD_POLICY_ILLEGAL_SEQUENCE_CHECK)
            : setting.getValue();
    return new PasswordIllegalSequenceValidator(Boolean.parseBoolean(enable));
  }

  private final List<PasswordValidator> providers;

  private final UserRepository userRepository;

  private final UserHistoryPasswordRepository userHistoryPasswordRepository;

  private final SettingRepository settingRepository;

  private final PasswordWeakLib passwordWeakLib;

  private final PasswordEncoder passwordEncoder;
}
