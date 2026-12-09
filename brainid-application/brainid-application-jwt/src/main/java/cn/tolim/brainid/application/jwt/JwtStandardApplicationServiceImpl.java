package cn.tolim.brainid.application.jwt;

import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;
import static tools.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES;

import cn.tolim.brainid.application.core.exception.AppNotExistException;
import cn.tolim.brainid.application.jwt.converter.AppJwtConfigConverter;
import cn.tolim.brainid.application.jwt.pojo.AppJwtSaveConfigParam;
import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.entity.app.AppJwtConfigEntity;
import cn.tolim.brainid.communal.entity.app.po.AppJwtConfigPO;
import cn.tolim.brainid.communal.enums.app.*;
import cn.tolim.brainid.communal.repository.app.*;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.util.BeanUtils;
import cn.tolim.brainid.support.validation.ValidationHelp;
import jakarta.validation.ConstraintViolationException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@Component
@Slf4j
public class JwtStandardApplicationServiceImpl extends AbstractJwtApplicationService {

  @Override
  public void saveConfig(String appId, Map<String, Object> config) {
    AppJwtSaveConfigParam model;
    try {
      ObjectMapper mapper = JsonMapper.builder().disable(FAIL_ON_UNKNOWN_PROPERTIES).build();
      String value = mapper.writeValueAsString(config);
      model = mapper.readValue(value, AppJwtSaveConfigParam.class);
    } catch (Exception e) {
      throw new BrainIdException(e.getMessage());
    }

    ValidationHelp.ValidationResult<AppJwtSaveConfigParam> validationResult =
        ValidationHelp.validateEntity(model);
    if (validationResult.isHasErrors()) {
      throw new ConstraintViolationException(validationResult.getConstraintViolations());
    }

    Optional<AppEntity> optional = appRepository.findById(appId);
    if (optional.isEmpty()) {
      AuditContext.setContent(
          "Failed to save configuration: application [" + appId + "] does not exist");
      log.error(AuditContext.getContent());
      throw new AppNotExistException();
    }
    AppEntity appEntity = optional.get();
    appEntity.setInitLoginUrl(model.getInitLoginUrl());
    appEntity.setConfigured(true);
    appRepository.save(appEntity);

    Optional<AppJwtConfigEntity> jwt = appJwtConfigRepository.findByAppId(appId);
    if (jwt.isEmpty()) {
      AuditContext.setContent(
          "Failed to save configuration: application [" + appId + "] does not exist");
      log.error(AuditContext.getContent());
      throw new AppNotExistException();
    }
    AppJwtConfigEntity entity = jwt.get();
    AppJwtConfigEntity formConfig = appJwtConfigConverter.appJwtSaveConfigParamToEntity(model);
    BeanUtils.merge(formConfig, entity, LAST_MODIFIED_BY, LAST_MODIFIED_TIME);
    appJwtConfigRepository.save(entity);
  }

  @Override
  public Object getConfig(String appId) {
    AppJwtConfigPO configPo = appJwtConfigRepository.getByAppId(appId);
    return appJwtConfigConverter.entityConverterToFormConfigResult(configPo);
  }

  @Override
  public String getCode() {
    return AppProtocol.JWT.getCode();
  }

  @Override
  public String getName() {
    return AppProtocol.JWT.getDesc();
  }

  @Override
  public String getDescription() {
    return "JWT (JSON Web Token) is an open JSON-based standard for securely transmitting claims"
        + " between applications. BrainID uses asymmetric cryptography: user state is signed"
        + " with a private key and verified by the application with the public key. It is"
        + " simple to integrate and suits distributed single sign-on scenarios.";
  }

  @Override
  public AppType getType() {
    return AppType.STANDARD;
  }

  @Override
  public AppProtocol getProtocol() {
    return AppProtocol.JWT;
  }

  @Override
  public String getBase64Icon() {
    return "data:image/svg+xml;base64,PHN2ZyB0PSIxNjYwOTc4MjExNDg3IiBjbGFzcz0iaWNvbiIgdmlld0JveD0iMCAwIDEwMjQgMTAyNCIgdmVyc2lvbj0iMS4xIiB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHAtaWQ9IjM4NzEiIHdpZHRoPSIyMDAiIGhlaWdodD0iMjAwIj48cGF0aCBkPSJNNTg5LjMxMiAyNzUuNDU2TDU4OC4yODggMGgtMTUzLjZsMS4wMjQgMjc1LjQ1NiA3Ni44IDEwNS40NzJ6IG0tMTUzLjYgNDcyLjA2NHYyNzYuNDhoMTUzLjZ2LTI3Ni40OEw1MTIuNTEyIDY0Mi4wNDh6IiBmaWxsPSIjRkZGRkZGIiBwLWlkPSIzODcyIj48L3BhdGg+PHBhdGggZD0iTTU4OS4zMTIgNzQ3LjUybDE2MS43OTIgMjIzLjIzMiAxMjMuOTA0LTkwLjExMi0xNjEuNzkyLTIyMy4yMzItMTIzLjkwNC0zOS45MzZ6IG0tMTUzLjYtNDcyLjA2NEwyNzIuODk2IDUyLjIyNGwtMTIzLjkwNCA5MC4xMTJMMzEwLjc4NCAzNjUuNTY4bDEyNC45MjggMzkuOTM2eiIgZmlsbD0iIzAwRjJFNiIgcC1pZD0iMzg3MyI+PC9wYXRoPjxwYXRoIGQ9Ik0zMTAuNzg0IDM2NS41NjhMNDguNjQgMjgwLjU3NiAxLjUzNiA0MjUuOTg0IDI2My42OCA1MTJsMTIzLjkwNC00MC45NnogbTMyNS42MzIgMTg2LjM2OGw3Ni44IDEwNS40NzIgMjYyLjE0NCA4NC45OTIgNDcuMTA0LTE0NS40MDgtMjYyLjE0NC04NC45OTJ6IiBmaWxsPSIjMDBCOUYxIiBwLWlkPSIzODc0Ij48L3BhdGg+PHBhdGggZD0iTTc2MC4zMiA1MTJsMjYyLjE0NC04Ni4wMTYtNDcuMTA0LTE0NS40MDhMNzEzLjIxNiAzNjUuNTY4bC03Ni44IDEwNS40NzJ6IG0tNDk2LjY0IDBMMS41MzYgNTk2Ljk5MiA0OC42NCA3NDIuNGwyNjIuMTQ0LTg0Ljk5MiA3Ni44LTEwNS40NzJ6IiBmaWxsPSIjRDYzQUZGIiBwLWlkPSIzODc1Ij48L3BhdGg+PHBhdGggZD0iTTMxMC43ODQgNjU3LjQwOEwxNDguOTkyIDg4MC42NGwxMjMuOTA0IDkwLjExMiAxNjIuODE2LTIyMy4yMzJWNjE3LjQ3MnpNNzEzLjIxNiAzNjUuNTY4bDE2MS43OTItMjIzLjIzMi0xMjMuOTA0LTkwLjExMi0xNjEuNzkyIDIyMy4yMzJ2MTMwLjA0OHoiIGZpbGw9IiNGQjAxNUIiIHAtaWQ9IjM4NzYiPjwvcGF0aD48L3N2Zz4=";
  }

  @Override
  public String create(String name, String icon, String remark, List<String> groups) {

    AppEntity appEntity = createApp(name, icon, remark, groups, AuthorizationType.AUTHORIZATION);

    AppJwtConfigEntity jwtConfigEntity = new AppJwtConfigEntity();
    jwtConfigEntity.setAppId(appEntity.getId());
    jwtConfigEntity.setBindingType(JwtBindingType.POST);

    jwtConfigEntity.setIdTokenSubjectType(JwtIdTokenSubjectType.USER_ID);

    jwtConfigEntity.setIdTokenTimeToLive(Duration.ofSeconds(600));
    appJwtConfigRepository.save(jwtConfigEntity);

    createCertificate(appEntity.getId(), appEntity.getCode(), AppCertUsingType.JWT_ENCRYPT);
    return String.valueOf(appEntity.getId());
  }

  private final AppJwtConfigConverter appJwtConfigConverter;

  public JwtStandardApplicationServiceImpl(
      AppJwtConfigRepository appJwtConfigRepository,
      AppGroupAssociationRepository appGroupAssociationRepository,
      AppJwtConfigConverter appJwtConfigConverter,
      AppCertRepository appCertRepository,
      AppRepository appRepository,
      AppAccountRepository appAccountRepository,
      AppAccessPolicyRepository appAccessPolicyRepository) {
    super(
        appJwtConfigRepository,
        appGroupAssociationRepository,
        appCertRepository,
        appRepository,
        appAccountRepository,
        appAccessPolicyRepository);
    this.appJwtConfigConverter = appJwtConfigConverter;
  }
}
