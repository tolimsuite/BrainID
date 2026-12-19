package cn.tolim.brainid.application.cas;

import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;
import static tools.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES;

import cn.tolim.brainid.application.cas.converter.AppCasConfigConverter;
import cn.tolim.brainid.application.cas.pojo.AppCasSaveConfigParam;
import cn.tolim.brainid.application.core.exception.AppNotExistException;
import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.communal.entity.app.AppCasConfigEntity;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.entity.app.po.AppCasConfigPO;
import cn.tolim.brainid.communal.enums.app.AppProtocol;
import cn.tolim.brainid.communal.enums.app.AppType;
import cn.tolim.brainid.communal.enums.app.AuthorizationType;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.app.AppCasConfigRepository;
import cn.tolim.brainid.communal.repository.app.AppGroupAssociationRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.BeanUtils;
import cn.tolim.brainid.support.validation.ValidationHelp;
import jakarta.validation.ConstraintViolationException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
public class CasStandardApplicationServiceImpl extends AbstractCasApplicationService {

  @Override
  public void saveConfig(String appId, Map<String, Object> config) {
    AppCasSaveConfigParam model;
    try {
      ObjectMapper mapper = JsonMapper.builder().disable(FAIL_ON_UNKNOWN_PROPERTIES).build();
      String value = mapper.writeValueAsString(config);
      model = mapper.readValue(value, AppCasSaveConfigParam.class);
    } catch (Exception e) {
      throw new BrainIdException(e.getMessage());
    }

    ValidationHelp.ValidationResult<AppCasSaveConfigParam> validationResult =
        ValidationHelp.validateEntity(model);
    if (validationResult.isHasErrors()) {
      throw new ConstraintViolationException(validationResult.getConstraintViolations());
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

    Optional<AppCasConfigEntity> cas = appCasConfigRepository.findByAppId(appId);
    if (cas.isEmpty()) {
      AuditContext.setContent(Messages.get("log.application.config.save_failed", appId));
      log.error(AuditContext.getContent());
      throw new AppNotExistException();
    }
    AppCasConfigEntity entity = cas.get();
    AppCasConfigEntity casConfig = appCasConfigConverter.appCasSaveConfigParamToEntity(model);
    BeanUtils.merge(casConfig, entity, LAST_MODIFIED_BY, LAST_MODIFIED_TIME);
    appCasConfigRepository.save(entity);
  }

  @Override
  public Object getConfig(String appId) {
    AppCasConfigPO po = appCasConfigRepository.getByAppId(appId);
    return appCasConfigConverter.entityConverterToCasConfigResult(po);
  }

  @Override
  public String getCode() {
    return AppProtocol.CAS.getCode();
  }

  @Override
  public String getName() {
    return AppProtocol.CAS.getDesc();
  }

  @Override
  public String getDescription() {
    return Messages.get("application.cas.description");
  }

  @Override
  public AppType getType() {
    return AppType.STANDARD;
  }

  @Override
  public AppProtocol getProtocol() {
    return AppProtocol.CAS;
  }

  @Override
  public String getBase64Icon() {
    return "data:image/svg+xml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHZpZXdCb3g9IjAgMCA2NCA2NCI+PHJlY3Qgd2lkdGg9IjY0IiBoZWlnaHQ9IjY0IiByeD0iMTIiIGZpbGw9IiMyZjZmZWQiLz48cGF0aCBkPSJNMzIgMTNhMTkgMTkgMCAxIDAgMTUuOSAyOS40bC02LjMtNGExMSAxMSAwIDEgMSAwLTEyLjhsNi4zLTRBMTkgMTkgMCAwIDAgMzIgMTN6IiBmaWxsPSIjZmZmIi8+PC9zdmc+";
  }

  @Override
  public String create(String name, String icon, String remark, List<String> groups) {
    AppEntity appEntity = createApp(name, icon, remark, groups, AuthorizationType.AUTHORIZATION);
    AppCasConfigEntity configEntity = new AppCasConfigEntity();
    configEntity.setAppId(appEntity.getId());
    configEntity.setServiceUrls(Set.of());
    configEntity.setTicketTimeToLive(Duration.ofSeconds(60));
    configEntity.setPgtTimeToLive(Duration.ofSeconds(28800));
    appCasConfigRepository.save(configEntity);
    return String.valueOf(appEntity.getId());
  }

  private final AppCasConfigConverter appCasConfigConverter;

  protected CasStandardApplicationServiceImpl(
      AppCasConfigRepository appCasConfigRepository,
      AppAccountRepository appAccountRepository,
      AppGroupAssociationRepository appGroupAssociationRepository,
      AppRepository appRepository,
      AppCasConfigConverter appCasConfigConverter,
      AppAccessPolicyRepository appAccessPolicyRepository) {
    super(
        appCasConfigRepository,
        appAccountRepository,
        appGroupAssociationRepository,
        appRepository,
        appAccessPolicyRepository);
    this.appCasConfigConverter = appCasConfigConverter;
  }
}
