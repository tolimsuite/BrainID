package cn.tolim.brainid.mgt.service.setting.impl;

import static cn.tolim.brainid.core.setting.PasswordPolicySettingConstants.PASSWORD_POLICY_KEYS;

import cn.tolim.brainid.communal.constant.ConfigBeanNameConstants;
import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.mgt.converter.setting.PasswordPolicyConverter;
import cn.tolim.brainid.mgt.pojo.result.setting.PasswordPolicyConfigResult;
import cn.tolim.brainid.mgt.pojo.result.setting.WeakPasswordLibListResult;
import cn.tolim.brainid.mgt.pojo.save.setting.PasswordPolicySaveParam;
import cn.tolim.brainid.mgt.service.setting.PasswordPolicyService;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.security.password.weak.PasswordWeakLib;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordPolicyServiceImpl extends SettingServiceImpl implements PasswordPolicyService {

  @Override
  public PasswordPolicyConfigResult getPasswordPolicyConfig() {
    List<SettingEntity> list = settingRepository.findByNameIn(PASSWORD_POLICY_KEYS);
    return passwordPolicyConverter.entityConvertToPasswordPolicyConfigResult(list);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean savePasswordPolicyConfig(PasswordPolicySaveParam param) {

    PASSWORD_POLICY_KEYS.forEach(settingRepository::deleteByName);

    List<SettingEntity> list =
        passwordPolicyConverter.passwordPolicySaveParamConvertToEntity(param);
    Boolean save = settingRepository.save(list);

    ApplicationContextHelp.refresh(ConfigBeanNameConstants.DEFAULT_PASSWORD_POLICY_MANAGER);
    return save;
  }

  @Override
  public List<WeakPasswordLibListResult> getWeakPasswordLibList() {
    List<WeakPasswordLibListResult> results = new ArrayList<>();
    List<String> list = passwordWeakLib.getWordList();
    for (String value : list) {
      results.add(new WeakPasswordLibListResult(value));
    }
    return results;
  }

  private final PasswordPolicyConverter passwordPolicyConverter;

  private final SettingRepository settingRepository;

  private final PasswordWeakLib passwordWeakLib;

  public PasswordPolicyServiceImpl(
      SettingRepository settingsRepository,
      PasswordPolicyConverter passwordPolicyConverter,
      SettingRepository settingRepository,
      PasswordWeakLib passwordWeakLib) {
    super(settingsRepository);
    this.passwordPolicyConverter = passwordPolicyConverter;
    this.settingRepository = settingRepository;
    this.passwordWeakLib = passwordWeakLib;
  }
}
