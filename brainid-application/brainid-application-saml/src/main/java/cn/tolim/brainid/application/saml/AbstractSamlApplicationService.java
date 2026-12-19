package cn.tolim.brainid.application.saml;

import cn.tolim.brainid.application.core.AbstractCertApplicationService;
import cn.tolim.brainid.application.core.exception.AppCertNotExistException;
import cn.tolim.brainid.application.core.exception.AppNotExistException;
import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.communal.entity.app.AppCertEntity;
import cn.tolim.brainid.communal.entity.app.po.AppSamlConfigPO;
import cn.tolim.brainid.communal.enums.app.AppCertUsingType;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.communal.repository.app.AppCertRepository;
import cn.tolim.brainid.communal.repository.app.AppGroupAssociationRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.communal.repository.app.AppSamlConfigRepository;
import java.util.Objects;
import java.util.Optional;

public abstract class AbstractSamlApplicationService extends AbstractCertApplicationService
    implements SamlApplicationService {

  protected final AppSamlConfigRepository appSamlConfigRepository;

  @Override
  public void delete(String appId) {
    appRepository.deleteById(appId);
    appAccountRepository.deleteAllByAppId(appId);
    appAccessPolicyRepository.deleteAllByAppId(appId);
    appSamlConfigRepository.deleteByAppId(appId);
    appCertRepository.deleteByAppId(appId);
  }

  @Override
  public SamlProtocolConfig getProtocolConfig(String appCode) {
    AppSamlConfigPO configPo = appSamlConfigRepository.findByAppCode(appCode);
    if (Objects.isNull(configPo)) {
      throw new AppNotExistException();
    }
    Optional<AppCertEntity> cert =
        appCertRepository.findByAppIdAndUsingType(
            configPo.getAppId(), AppCertUsingType.SAML_SIGNING);
    if (cert.isEmpty()) {
      throw new AppCertNotExistException();
    }
    AppCertEntity signingCert = cert.get();
    return SamlProtocolConfig.builder()
        .appId(String.valueOf(configPo.getAppId()))
        .clientId(configPo.getClientId())
        .appName(configPo.getAppName())
        .clientSecret(configPo.getClientSecret())
        .appCode(configPo.getAppCode())
        .appTemplate(configPo.getAppTemplate())
        .spEntityId(configPo.getSpEntityId())
        .acsUrl(configPo.getAcsUrl())
        .nameIdFormat(configPo.getNameIdFormat())
        .nameIdValueType(configPo.getNameIdValueType())
        .assertionTimeToLive(configPo.getAssertionTimeToLive())
        .signAssertion(configPo.getSignAssertion())
        .sloUrl(configPo.getSloUrl())
        .spSigningCertificate(configPo.getSpSigningCertificate())
        .requireSignedRequests(configPo.getRequireSignedRequests())
        .encryptAssertion(configPo.getEncryptAssertion())
        .spEncryptionCertificate(configPo.getSpEncryptionCertificate())
        .signingPrivateKey(signingCert.getPrivateKey())
        .signingCertificate(signingCert.getCert())
        .configured(configPo.getConfigured())
        .build();
  }

  protected AbstractSamlApplicationService(
      AppSamlConfigRepository appSamlConfigRepository,
      AppCertRepository appCertRepository,
      AppGroupAssociationRepository appGroupAssociationRepository,
      AppAccountRepository appAccountRepository,
      AppAccessPolicyRepository appAccessPolicyRepository,
      AppRepository appRepository) {
    super(
        appCertRepository,
        appGroupAssociationRepository,
        appAccountRepository,
        appAccessPolicyRepository,
        appRepository);
    this.appSamlConfigRepository = appSamlConfigRepository;
  }
}
