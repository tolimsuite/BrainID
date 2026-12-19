package cn.tolim.brainid.application.cas;

import cn.tolim.brainid.application.cas.model.CasProtocolConfig;
import cn.tolim.brainid.application.core.AbstractApplicationService;
import cn.tolim.brainid.application.core.exception.AppNotExistException;
import cn.tolim.brainid.communal.entity.app.po.AppCasConfigPO;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.communal.repository.app.AppCasConfigRepository;
import cn.tolim.brainid.communal.repository.app.AppGroupAssociationRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import java.util.Objects;

public abstract class AbstractCasApplicationService extends AbstractApplicationService
    implements CasApplicationService {

  protected final AppCasConfigRepository appCasConfigRepository;

  protected final AppAccessPolicyRepository appAccessPolicyRepository;

  @Override
  public void delete(String appId) {
    appRepository.deleteById(appId);
    appAccountRepository.deleteAllByAppId(appId);
    appAccessPolicyRepository.deleteAllByAppId(appId);
    appCasConfigRepository.deleteByAppId(appId);
  }

  @Override
  public CasProtocolConfig getProtocolConfig(String appCode) {
    AppCasConfigPO configPo = appCasConfigRepository.findByAppCode(appCode);
    if (Objects.isNull(configPo)) {
      throw new AppNotExistException();
    }
    return CasProtocolConfig.builder()
        .appId(String.valueOf(configPo.getAppId()))
        .clientId(configPo.getClientId())
        .appName(configPo.getAppName())
        .clientSecret(configPo.getClientSecret())
        .appCode(configPo.getAppCode())
        .appTemplate(configPo.getAppTemplate())
        .serviceUrls(configPo.getServiceUrls())
        .ticketTimeToLive(configPo.getTicketTimeToLive())
        .pgtTimeToLive(configPo.getPgtTimeToLive())
        .configured(configPo.getConfigured())
        .build();
  }

  protected AbstractCasApplicationService(
      AppCasConfigRepository appCasConfigRepository,
      AppAccountRepository appAccountRepository,
      AppGroupAssociationRepository appGroupAssociationRepository,
      AppRepository appRepository,
      AppAccessPolicyRepository appAccessPolicyRepository) {
    super(appAccountRepository, appGroupAssociationRepository, appRepository);
    this.appCasConfigRepository = appCasConfigRepository;
    this.appAccessPolicyRepository = appAccessPolicyRepository;
  }
}
