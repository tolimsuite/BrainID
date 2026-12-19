package cn.tolim.brainid.application.form;

import cn.tolim.brainid.application.core.AbstractApplicationService;
import cn.tolim.brainid.application.form.model.FormProtocolConfig;
import cn.tolim.brainid.communal.entity.app.AppFormConfigEntity;
import cn.tolim.brainid.communal.entity.app.po.AppFormConfigPO;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.communal.repository.app.AppFormConfigRepository;
import cn.tolim.brainid.communal.repository.app.AppGroupAssociationRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import java.util.ArrayList;
import java.util.List;

public abstract class AbstractFormApplicationService extends AbstractApplicationService
    implements FormApplicationService {

  @Override
  public void delete(String appId) {

    appRepository.deleteById(appId);

    appAccountRepository.deleteAllByAppId(appId);

    appAccessPolicyRepository.deleteAllByAppId(appId);

    appFormConfigRepository.deleteByAppId(appId);
  }

  @Override
  public FormProtocolConfig getProtocolConfig(String appCode) {
    AppFormConfigPO configPo = appFormConfigRepository.findByAppCode(appCode);

    FormProtocolConfig.FormProtocolConfigBuilder<?, ?> configBuilder = FormProtocolConfig.builder();
    if (configPo.getAppId() != null) {
      configBuilder.appId(String.valueOf(configPo.getAppId()));
    }

    configBuilder.clientId(configPo.getClientId());
    configBuilder.clientSecret(configPo.getClientSecret());
    configBuilder.appCode(configPo.getAppCode());
    configBuilder.appName(configPo.getAppName());
    configBuilder.appTemplate(configPo.getAppTemplate());
    configBuilder.loginUrl(configPo.getLoginUrl());
    configBuilder.usernameField(configPo.getUsernameField());
    configBuilder.passwordField(configPo.getPasswordField());
    configBuilder.usernameEncryptType(configPo.getUsernameEncryptType());
    configBuilder.usernameEncryptKey(configPo.getUsernameEncryptKey());
    configBuilder.passwordEncryptType(configPo.getPasswordEncryptType());
    configBuilder.passwordEncryptKey(configPo.getPasswordEncryptKey());
    configBuilder.submitType(configPo.getSubmitType());
    List<AppFormConfigEntity.OtherField> list = configPo.getOtherField();
    if (list != null) {
      configBuilder.otherField(new ArrayList<>(list));
    }
    configBuilder.configured(configPo.getConfigured());
    return configBuilder.build();
  }

  protected final AppFormConfigRepository appFormConfigRepository;

  protected final AppAccessPolicyRepository appAccessPolicyRepository;

  protected AbstractFormApplicationService(
      AppRepository appRepository,
      AppGroupAssociationRepository appGroupAssociationRepository,
      AppAccountRepository appAccountRepository,
      AppFormConfigRepository appFormConfigRepository,
      AppAccessPolicyRepository appAccessPolicyRepository) {
    super(appAccountRepository, appGroupAssociationRepository, appRepository);
    this.appFormConfigRepository = appFormConfigRepository;
    this.appAccessPolicyRepository = appAccessPolicyRepository;
  }
}
