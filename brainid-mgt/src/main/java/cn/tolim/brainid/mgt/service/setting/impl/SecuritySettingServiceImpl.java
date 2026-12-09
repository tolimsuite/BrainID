package cn.tolim.brainid.mgt.service.setting.impl;

import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.DEFAULT_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_BASIC_KEY;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.core.security.session.Session;
import cn.tolim.brainid.mgt.converter.setting.SecuritySettingConverter;
import cn.tolim.brainid.mgt.pojo.result.setting.SecurityBasicConfigResult;
import cn.tolim.brainid.mgt.pojo.save.setting.SecurityBasicSaveParam;
import cn.tolim.brainid.mgt.service.setting.SecuritySettingService;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.context.ServletContextService;
import java.util.List;
import java.util.concurrent.Executor;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SecuritySettingServiceImpl extends SettingServiceImpl
    implements SecuritySettingService {

  @Override
  public SecurityBasicConfigResult getBasicConfig() {

    List<SettingEntity> list = settingRepository.findByNameIn(SECURITY_BASIC_KEY);
    return securitySettingConverter.entityConvertToSecurityBasicConfigResult(list);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean saveBasicConfig(SecurityBasicSaveParam param) {

    SECURITY_BASIC_KEY.forEach(settingRepository::deleteByName);

    List<SettingEntity> list =
        securitySettingConverter.securityBasicSaveParamConvertToEntity(param);
    Boolean save = settingRepository.save(list);
    String currentSessionId = ServletContextService.getSession().getId();

    executor.execute(() -> {
      List<Object> principals = sessionRegistry.getAllPrincipals();
      principals.forEach(i -> {
        if (i instanceof Session) {
          if (!((Session) i).getSessionId().equals(currentSessionId)) {
            sessionRegistry.getSessionInformation(((Session) i).getSessionId()).expireNow();
          }
        }
      });
    });

    ApplicationContextHelp.refresh(DEFAULT_SECURITY_FILTER_CHAIN);
    return save;
  }

  private final SecuritySettingConverter securitySettingConverter;

  private final SettingRepository settingRepository;

  private final SessionRegistry sessionRegistry;

  private final Executor executor;

  public SecuritySettingServiceImpl(
      SettingRepository settingsRepository,
      SecuritySettingConverter securitySettingConverter,
      SettingRepository settingRepository,
      SessionRegistry sessionRegistry,
      AsyncConfigurer asyncConfigurer) {
    super(settingsRepository);
    this.securitySettingConverter = securitySettingConverter;
    this.settingRepository = settingRepository;
    this.sessionRegistry = sessionRegistry;
    this.executor = asyncConfigurer.getAsyncExecutor();
  }
}
