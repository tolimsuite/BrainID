package cn.tolim.brainid.mgt.converter.setting;

import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_DEFENSE_POLICY_FAILURE_COUNT;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.mgt.pojo.result.setting.SecurityDefensePolicyConfigResult;
import cn.tolim.brainid.mgt.pojo.save.setting.SecurityDefensePolicyParam;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Component;

@Component
public class SecurityDefensePolicyConverter {

  public List<SettingEntity> securityDefensePolicyParamToEntity(SecurityDefensePolicyParam param) {
    List<SettingEntity> list = new ArrayList<>();
    if (ObjectUtils.isNotEmpty(param.getContentSecurityPolicy())) {
      list.add(
          new SettingEntity()
              .setName(SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY)
              .setValue(String.valueOf(param.getContentSecurityPolicy())));
    }
    if (ObjectUtils.isNotEmpty(param.getLoginFailureDuration())) {
      list.add(
          new SettingEntity()
              .setName(SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION)
              .setValue(String.valueOf(param.getLoginFailureDuration())));
    }
    if (ObjectUtils.isNotEmpty(param.getLoginFailureCount())) {
      list.add(
          new SettingEntity()
              .setName(SECURITY_DEFENSE_POLICY_FAILURE_COUNT)
              .setValue(String.valueOf(param.getLoginFailureCount())));
    }
    if (ObjectUtils.isNotEmpty(param.getAutoUnlockTime())) {
      list.add(
          new SettingEntity()
              .setName(SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME)
              .setValue(String.valueOf(param.getAutoUnlockTime())));
    }
    return list;
  }

  public SecurityDefensePolicyConfigResult entityToSecurityDefensePolicyConfigResult(
      List<SettingEntity> list) {
    SecurityDefensePolicyConfigResult result = new SecurityDefensePolicyConfigResult();
    Map<String, String> map =
        list.stream()
            .collect(
                Collectors.toMap(
                    SettingEntity::getName, SettingEntity::getValue, (key1, key2) -> key2));
    result.setContentSecurityPolicy(
        map.containsKey(SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY)
            ? map.get(SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY)
            : SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS.get(
                SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY));
    result.setAutoUnlockTime(
        Integer.valueOf(
            map.containsKey(SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME)
                ? map.get(SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME)
                : SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS.get(
                    SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME)));
    result.setLoginFailureDuration(
        Integer.valueOf(
            map.containsKey(SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION)
                ? map.get(SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION)
                : SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS.get(
                    SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION)));
    result.setLoginFailureCount(
        Integer.valueOf(
            map.containsKey(SECURITY_DEFENSE_POLICY_FAILURE_COUNT)
                ? map.get(SECURITY_DEFENSE_POLICY_FAILURE_COUNT)
                : SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS.get(
                    SECURITY_DEFENSE_POLICY_FAILURE_COUNT)));
    return result;
  }
}
