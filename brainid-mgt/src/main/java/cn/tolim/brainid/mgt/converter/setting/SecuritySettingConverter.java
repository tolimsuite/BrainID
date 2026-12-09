package cn.tolim.brainid.mgt.converter.setting;

import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_BASIC_DEFAULT_SETTINGS;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_BASIC_REMEMBER_ME_VALID_TIME;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_BASIC_SESSION_VALID_TIME;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_SESSION_MAXIMUM;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.VERIFY_CODE_VALID_TIME;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.mgt.pojo.result.setting.SecurityBasicConfigResult;
import cn.tolim.brainid.mgt.pojo.save.setting.SecurityBasicSaveParam;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Component;

@Component
public class SecuritySettingConverter {

  public SecurityBasicConfigResult entityConvertToSecurityBasicConfigResult(
      List<SettingEntity> list) {
    SecurityBasicConfigResult result = new SecurityBasicConfigResult();
    Map<String, String> map =
        list.stream()
            .collect(
                Collectors.toMap(
                    SettingEntity::getName, SettingEntity::getValue, (key1, key2) -> key2));
    result.setSessionValidTime(
        Integer.valueOf(
            map.containsKey(SECURITY_BASIC_SESSION_VALID_TIME)
                ? map.get(SECURITY_BASIC_SESSION_VALID_TIME)
                : SECURITY_BASIC_DEFAULT_SETTINGS.get(SECURITY_BASIC_SESSION_VALID_TIME)));
    result.setVerifyCodeValidTime(
        Integer.valueOf(
            map.containsKey(VERIFY_CODE_VALID_TIME)
                ? map.get(VERIFY_CODE_VALID_TIME)
                : SECURITY_BASIC_DEFAULT_SETTINGS.get(VERIFY_CODE_VALID_TIME)));
    result.setRememberMeValidTime(
        Integer.valueOf(
            map.containsKey(SECURITY_BASIC_REMEMBER_ME_VALID_TIME)
                ? map.get(SECURITY_BASIC_REMEMBER_ME_VALID_TIME)
                : SECURITY_BASIC_DEFAULT_SETTINGS.get(SECURITY_BASIC_REMEMBER_ME_VALID_TIME)));
    result.setSessionMaximum(
        Integer.valueOf(
            map.containsKey(SECURITY_SESSION_MAXIMUM)
                ? map.get(SECURITY_SESSION_MAXIMUM)
                : SECURITY_BASIC_DEFAULT_SETTINGS.get(SECURITY_SESSION_MAXIMUM)));
    return result;
  }

  public List<SettingEntity> securityBasicSaveParamConvertToEntity(SecurityBasicSaveParam param) {
    List<SettingEntity> list = new ArrayList<>();
    if (ObjectUtils.isNotEmpty(param.getSessionValidTime())) {
      list.add(
          new SettingEntity()
              .setName(SECURITY_BASIC_SESSION_VALID_TIME)
              .setValue(String.valueOf(param.getSessionValidTime())));
    }
    if (ObjectUtils.isNotEmpty(param.getRememberMeValidTime())) {
      list.add(
          new SettingEntity()
              .setName(SECURITY_BASIC_REMEMBER_ME_VALID_TIME)
              .setValue(String.valueOf(param.getRememberMeValidTime())));
    }
    if (ObjectUtils.isNotEmpty(param.getSessionMaximum())) {
      list.add(
          new SettingEntity()
              .setName(SECURITY_SESSION_MAXIMUM)
              .setValue(String.valueOf(param.getSessionMaximum())));
    }
    if (ObjectUtils.isNotEmpty(param.getVerifyCodeValidTime())) {
      list.add(
          new SettingEntity()
              .setName(VERIFY_CODE_VALID_TIME)
              .setValue(String.valueOf(param.getVerifyCodeValidTime())));
    }
    return list;
  }
}
