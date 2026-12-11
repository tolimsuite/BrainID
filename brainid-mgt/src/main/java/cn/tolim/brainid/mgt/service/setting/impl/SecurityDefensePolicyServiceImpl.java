package cn.tolim.brainid.mgt.service.setting.impl;

import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.DEFAULT_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_DEFENSE_POLICY_KEY;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.mgt.converter.setting.SecurityDefensePolicyConverter;
import cn.tolim.brainid.mgt.pojo.result.setting.SecurityDefensePolicyConfigResult;
import cn.tolim.brainid.mgt.pojo.save.setting.SecurityDefensePolicyParam;
import cn.tolim.brainid.mgt.service.setting.SecurityDefensePolicyService;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.util.ContentSecurityPolicyUtils;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class SecurityDefensePolicyServiceImpl extends SettingServiceImpl
    implements SecurityDefensePolicyService {

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean saveSecurityDefensePolicyConfig(SecurityDefensePolicyParam param) {
    String contentSecurityPolicy = param.getContentSecurityPolicy();
    try {
      ContentSecurityPolicyUtils.parse(contentSecurityPolicy);
    } catch (IllegalArgumentException e) {
      log.error(Messages.get("log.mgt.security.defense_policy_parse_failed"), e);
      throw new BrainIdException(
          Messages.get("error.mgt.security.invalid_content_security_policy"));
    }

    List<SettingEntity> list =
        securityDefensePolicyConverter.securityDefensePolicyParamToEntity(param);
    Boolean save = settingRepository.save(list);
    ApplicationContextHelp.refresh(DEFAULT_SECURITY_FILTER_CHAIN);
    return save;
  }

  @Override
  public SecurityDefensePolicyConfigResult getSecurityPolicyConfig() {

    List<SettingEntity> list = settingRepository.findByNameIn(SECURITY_DEFENSE_POLICY_KEY);
    return securityDefensePolicyConverter.entityToSecurityDefensePolicyConfigResult(list);
  }

  private final SecurityDefensePolicyConverter securityDefensePolicyConverter;
  private final SettingRepository settingRepository;

  public SecurityDefensePolicyServiceImpl(
      SettingRepository settingRepository,
      SecurityDefensePolicyConverter securityDefensePolicyConverter) {
    super(settingRepository);
    this.securityDefensePolicyConverter = securityDefensePolicyConverter;
    this.settingRepository = settingRepository;
  }
}
