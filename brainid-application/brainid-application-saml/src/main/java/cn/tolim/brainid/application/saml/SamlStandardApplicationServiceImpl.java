package cn.tolim.brainid.application.saml;

import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;
import static tools.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES;

import cn.tolim.brainid.application.core.exception.AppNotExistException;
import cn.tolim.brainid.application.saml.converter.AppSamlConfigConverter;
import cn.tolim.brainid.application.saml.pojo.AppSamlSaveConfigParam;
import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.entity.app.AppSamlConfigEntity;
import cn.tolim.brainid.communal.entity.app.po.AppSamlConfigPO;
import cn.tolim.brainid.communal.enums.app.AppCertUsingType;
import cn.tolim.brainid.communal.enums.app.AppProtocol;
import cn.tolim.brainid.communal.enums.app.AppType;
import cn.tolim.brainid.communal.enums.app.AuthorizationType;
import cn.tolim.brainid.communal.enums.app.SamlNameIdFormat;
import cn.tolim.brainid.communal.enums.app.SamlNameIdValueType;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.communal.repository.app.AppCertRepository;
import cn.tolim.brainid.communal.repository.app.AppGroupAssociationRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.communal.repository.app.AppSamlConfigRepository;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.BeanUtils;
import cn.tolim.brainid.support.util.CertUtils;
import cn.tolim.brainid.support.validation.ValidationHelp;
import jakarta.validation.ConstraintViolationException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
public class SamlStandardApplicationServiceImpl extends AbstractSamlApplicationService {

  @Override
  public void saveConfig(String appId, Map<String, Object> config) {
    AppSamlSaveConfigParam model;
    try {
      ObjectMapper mapper = JsonMapper.builder().disable(FAIL_ON_UNKNOWN_PROPERTIES).build();
      String value = mapper.writeValueAsString(config);
      model = mapper.readValue(value, AppSamlSaveConfigParam.class);
    } catch (Exception e) {
      throw new BrainIdException(e.getMessage());
    }

    ValidationHelp.ValidationResult<AppSamlSaveConfigParam> validationResult =
        ValidationHelp.validateEntity(model);
    if (validationResult.isHasErrors()) {
      throw new ConstraintViolationException(validationResult.getConstraintViolations());
    }
    if (StringUtils.isNotBlank(model.getSpSigningCertificate())) {
      CertUtils.loadCertFromString(model.getSpSigningCertificate());
    }
    if (StringUtils.isNotBlank(model.getSpEncryptionCertificate())) {
      CertUtils.loadCertFromString(model.getSpEncryptionCertificate());
    }

    Optional<AppEntity> optional = appRepository.findById(appId);
    if (optional.isEmpty()) {
      AuditContext.setContent(Messages.get("log.application.config.save_failed", appId));
      log.error(AuditContext.getContent());
      throw new AppNotExistException();
    }
    AppEntity appEntity = optional.get();
    appEntity.setConfigured(true);
    appEntity.setInitLoginUrl(model.getInitLoginUrl());
    appRepository.save(appEntity);

    Optional<AppSamlConfigEntity> saml = appSamlConfigRepository.findByAppId(appId);
    if (saml.isEmpty()) {
      AuditContext.setContent(Messages.get("log.application.config.save_failed", appId));
      log.error(AuditContext.getContent());
      throw new AppNotExistException();
    }
    AppSamlConfigEntity entity = saml.get();
    AppSamlConfigEntity samlConfig = appSamlConfigConverter.appSamlSaveConfigParamToEntity(model);
    BeanUtils.merge(samlConfig, entity, LAST_MODIFIED_BY, LAST_MODIFIED_TIME);
    appSamlConfigRepository.save(entity);
  }

  @Override
  public Object getConfig(String appId) {
    AppSamlConfigPO po = appSamlConfigRepository.getByAppId(appId);
    return appSamlConfigConverter.entityConverterToSamlConfigResult(po);
  }

  @Override
  public String getCode() {
    return AppProtocol.SAML.getCode();
  }

  @Override
  public String getName() {
    return AppProtocol.SAML.getDesc();
  }

  @Override
  public String getDescription() {
    return Messages.get("application.saml.description");
  }

  @Override
  public AppType getType() {
    return AppType.STANDARD;
  }

  @Override
  public AppProtocol getProtocol() {
    return AppProtocol.SAML;
  }

  @Override
  public String getBase64Icon() {
    return "data:image/svg+xml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHZpZXdCb3g9IjAgMCA2NCA2NCI+PHJlY3Qgd2lkdGg9IjY0IiBoZWlnaHQ9IjY0IiByeD0iMTIiIGZpbGw9IiMwZjc2NmUiLz48cGF0aCBkPSJNMjAgMThoMjR2NkgyMHptMCAxMWgyNHY2SDIwem0wIDExaDE2djZIMjB6IiBmaWxsPSIjZmZmIi8+PGNpcmNsZSBjeD0iNDUiIGN5PSI0MyIgcj0iNyIgZmlsbD0iI2Y1OWUwYiIvPjwvc3ZnPg==";
  }

  @Override
  public String create(String name, String icon, String remark, List<String> groups) {
    AppEntity appEntity = createApp(name, icon, remark, groups, AuthorizationType.AUTHORIZATION);
    AppSamlConfigEntity configEntity = new AppSamlConfigEntity();
    configEntity.setAppId(appEntity.getId());
    configEntity.setNameIdFormat(SamlNameIdFormat.UNSPECIFIED);
    configEntity.setNameIdValueType(SamlNameIdValueType.USERNAME);
    configEntity.setAssertionTimeToLive(Duration.ofSeconds(300));
    configEntity.setSignAssertion(true);
    configEntity.setRequireSignedRequests(false);
    configEntity.setEncryptAssertion(false);
    appSamlConfigRepository.save(configEntity);
    createCertificate(appEntity.getId(), appEntity.getCode(), AppCertUsingType.SAML_SIGNING);
    return String.valueOf(appEntity.getId());
  }

  private final AppSamlConfigConverter appSamlConfigConverter;

  protected SamlStandardApplicationServiceImpl(
      AppSamlConfigRepository appSamlConfigRepository,
      AppCertRepository appCertRepository,
      AppGroupAssociationRepository appGroupAssociationRepository,
      AppAccountRepository appAccountRepository,
      AppAccessPolicyRepository appAccessPolicyRepository,
      AppRepository appRepository,
      AppSamlConfigConverter appSamlConfigConverter) {
    super(
        appSamlConfigRepository,
        appCertRepository,
        appGroupAssociationRepository,
        appAccountRepository,
        appAccessPolicyRepository,
        appRepository);
    this.appSamlConfigConverter = appSamlConfigConverter;
  }
}
