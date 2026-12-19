package cn.tolim.brainid.application.jwt;

import cn.tolim.brainid.application.core.AbstractCertApplicationService;
import cn.tolim.brainid.application.core.exception.AppCertNotExistException;
import cn.tolim.brainid.application.core.exception.AppNotExistException;
import cn.tolim.brainid.application.jwt.model.JwtProtocolConfig;
import cn.tolim.brainid.communal.entity.app.AppCertEntity;
import cn.tolim.brainid.communal.entity.app.po.AppJwtConfigPO;
import cn.tolim.brainid.communal.enums.app.AppCertUsingType;
import cn.tolim.brainid.communal.repository.app.*;
import java.util.Objects;
import java.util.Optional;

public abstract class AbstractJwtApplicationService extends AbstractCertApplicationService
    implements JwtApplicationService {

  protected final AppCertRepository appCertRepository;

  protected final AppRepository appRepository;

  protected final AppJwtConfigRepository appJwtConfigRepository;

  @Override
  public void delete(String appId) {

    appRepository.deleteById(appId);

    appAccountRepository.deleteAllByAppId(appId);

    appAccessPolicyRepository.deleteAllByAppId(appId);

    appJwtConfigRepository.deleteByAppId(appId);

    appCertRepository.deleteByAppId(appId);
  }

  @Override
  public JwtProtocolConfig getProtocolConfig(String appCode) {
    AppJwtConfigPO configPo = appJwtConfigRepository.findByAppCode(appCode);
    if (Objects.isNull(configPo)) {
      throw new AppNotExistException();
    }
    Optional<AppCertEntity> entity =
        appCertRepository.findByAppIdAndUsingType(
            configPo.getAppId(), AppCertUsingType.JWT_ENCRYPT);
    if (entity.isEmpty()) {
      throw new AppCertNotExistException();
    }

    JwtProtocolConfig.JwtProtocolConfigBuilder<?, ?> jwtProtocolConfig =
        JwtProtocolConfig.builder();

    jwtProtocolConfig
        .appId(String.valueOf(configPo.getAppId()))
        .clientId(configPo.getClientId())
        .appName(configPo.getAppName())
        .clientSecret(configPo.getClientSecret())
        .appCode(configPo.getAppCode())
        .appTemplate(configPo.getAppTemplate())
        .redirectUrl(configPo.getRedirectUrl())
        .targetLinkUrl(configPo.getTargetLinkUrl())
        .bindingType(configPo.getBindingType())
        .idTokenTimeToLive(Objects.toString(configPo.getIdTokenTimeToLive().toSeconds(), ""))
        .idTokenSubjectType(configPo.getIdTokenSubjectType())
        .postLogoutRedirectUri(
            org.apache.commons.lang3.StringUtils.defaultIfBlank(
                configPo.getPostLogoutRedirectUri(), configPo.getTargetLinkUrl()))
        .configured(configPo.getConfigured());

    entity.ifPresent(appCert -> {
      jwtProtocolConfig.jwtPrivateKey(appCert.getPrivateKey());
      jwtProtocolConfig.jwtPublicKey(appCert.getPublicKey());
    });

    return jwtProtocolConfig.build();
  }

  protected AbstractJwtApplicationService(
      AppJwtConfigRepository appJwtConfigRepository,
      AppGroupAssociationRepository appGroupAssociationRepository,
      AppCertRepository appCertRepository,
      AppRepository appRepository,
      AppAccountRepository appAccountRepository,
      AppAccessPolicyRepository appAccessPolicyRepository) {
    super(
        appCertRepository,
        appGroupAssociationRepository,
        appAccountRepository,
        appAccessPolicyRepository,
        appRepository);
    this.appCertRepository = appCertRepository;
    this.appRepository = appRepository;
    this.appJwtConfigRepository = appJwtConfigRepository;
  }
}
