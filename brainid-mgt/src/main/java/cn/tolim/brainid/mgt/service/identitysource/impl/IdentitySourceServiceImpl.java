package cn.tolim.brainid.mgt.service.identitysource.impl;

import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.communal.constant.AccountConstants;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptionModule;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceRepository;
import cn.tolim.brainid.identitysource.dingtalk.DingTalkConfig;
import cn.tolim.brainid.identitysource.dingtalk.DingTalkConfigValidator;
import cn.tolim.brainid.identitysource.core.exception.IdentitySourceNotExistException;
import cn.tolim.brainid.identitysource.feishu.FeiShuConfig;
import cn.tolim.brainid.identitysource.feishu.FeiShuConfigValidator;
import cn.tolim.brainid.mgt.converter.identitysource.IdentitySourceConverter;
import cn.tolim.brainid.mgt.pojo.other.IdentitySourceConfigValidatorParam;
import cn.tolim.brainid.mgt.pojo.query.identity.IdentitySourceListQuery;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceListResult;
import cn.tolim.brainid.mgt.pojo.save.identitysource.IdentitySourceConfigSaveParam;
import cn.tolim.brainid.mgt.pojo.save.identitysource.IdentitySourceCreateParam;
import cn.tolim.brainid.mgt.pojo.save.identitysource.IdentitySourceCreateResult;
import cn.tolim.brainid.mgt.pojo.update.identity.IdentitySourceUpdateParam;
import cn.tolim.brainid.mgt.service.identitysource.IdentitySourceService;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.util.BeanUtils;
import java.util.Objects;
import java.util.Optional;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Service
@AllArgsConstructor
@CacheConfig(cacheNames = {AccountConstants.IDS_CACHE_NAME})
public class IdentitySourceServiceImpl implements IdentitySourceService {

  @Override
  public cn.tolim.brainid.support.repository.page.domain.Page<IdentitySourceListResult>
      getIdentitySourceList(IdentitySourceListQuery query, PageModel pageModel) {
    Specification<IdentitySourceEntity> specification =
        identitySourceConverter.queryIdentitySourceListParamConvertToPredicate(query);
    org.springframework.data.domain.Page<IdentitySourceEntity> list =
        identitySourceRepository.findAll(
            specification, PageRequest.of(pageModel.getCurrent(), pageModel.getPageSize()));
    return identitySourceConverter.entityConverterToIdentitySourceListResult(list);
  }

  @Override
  public IdentitySourceEntity getIdentitySource(String id) {
    Optional<IdentitySourceEntity> provider = identitySourceRepository.findById(id);
    return provider.orElse(null);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public IdentitySourceCreateResult createIdentitySource(IdentitySourceCreateParam param) {
    IdentitySourceEntity entity = identitySourceConverter.createParamConverterToEntity(param);
    identitySourceRepository.save(entity);
    AuditContext.setTarget(
        Target.builder()
            .id(entity.getId())
            .name(entity.getName())
            .type(TargetType.IDENTITY_SOURCE)
            .build());
    return new IdentitySourceCreateResult(entity.getId());
  }

  @Override
  public Boolean updateIdentitySource(IdentitySourceUpdateParam param) {
    IdentitySourceEntity source = identitySourceConverter.updateParamConverterToEntity(param);
    IdentitySourceEntity entity = getIdentitySource(param.getId());
    if (Objects.isNull(entity)) {
      throw new IdentitySourceNotExistException();
    }
    BeanUtils.merge(source, entity, LAST_MODIFIED_TIME, LAST_MODIFIED_BY);
    identitySourceRepository.save(entity);
    AuditContext.setTarget(
        Target.builder()
            .id(entity.getId())
            .name(entity.getName())
            .type(TargetType.IDENTITY_SOURCE)
            .build());
    return true;
  }

  @Override
  public Boolean disableIdentitySource(String id) {
    Optional<IdentitySourceEntity> optional = identitySourceRepository.findById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent(
          Messages.get("error.mgt.identity_source.operation_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }
    Integer count = identitySourceRepository.updateIdentitySourceStatus(id, Boolean.FALSE);
    AuditContext.setTarget(
        Target.builder()
            .id(id)
            .name(optional.get().getName())
            .type(TargetType.IDENTITY_SOURCE)
            .build());
    return count > 0;
  }

  @Override
  public Boolean enableIdentitySource(String id) {
    Optional<IdentitySourceEntity> optional = identitySourceRepository.findById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent(
          Messages.get("error.mgt.identity_source.operation_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }
    Integer count = identitySourceRepository.updateIdentitySourceStatus(id, Boolean.TRUE);
    AuditContext.setTarget(
        Target.builder()
            .id(id)
            .name(optional.get().getName())
            .type(TargetType.IDENTITY_SOURCE)
            .build());
    return count > 0;
  }

  @Override
  public Boolean deleteIdentitySource(String id) {
    Optional<IdentitySourceEntity> optional = identitySourceRepository.findById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent(
          Messages.get("error.mgt.identity_source.operation_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }
    identitySourceRepository.deleteById(id);
    AuditContext.setTarget(
        Target.builder()
            .id(id)
            .name(optional.get().getName())
            .type(TargetType.IDENTITY_SOURCE)
            .build());
    return true;
  }

  @Override
  public Boolean saveIdentitySourceConfig(IdentitySourceConfigSaveParam param) {
    IdentitySourceEntity entity = getIdentitySource(param.getId());
    if (Objects.isNull(entity)) {
      throw new IdentitySourceNotExistException();
    }

    IdentitySourceEntity source =
        identitySourceConverter.saveConfigParamConverterToEntity(param, entity.getProvider());

    BeanUtils.merge(source, entity, LAST_MODIFIED_BY, LAST_MODIFIED_TIME);
    identitySourceRepository.save(entity);
    AuditContext.setTarget(
        Target.builder()
            .id(entity.getId())
            .name(entity.getName())
            .type(TargetType.IDENTITY_SOURCE)
            .build());
    return true;
  }

  @Override
  public void updateStrategyConfig(String id, String strategyConfig) {
    Optional<IdentitySourceEntity> optional = identitySourceRepository.findById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent(
          Messages.get("error.mgt.identity_source.operation_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }
    identitySourceRepository.updateStrategyConfig(id, strategyConfig);
    AuditContext.setTarget(
        Target.builder()
            .id(id)
            .name(optional.get().getName())
            .type(TargetType.IDENTITY_SOURCE)
            .build());
  }

  @Override
  public Boolean identitySourceConfigValidator(IdentitySourceConfigValidatorParam param) {
    ObjectMapper objectMapper = EncryptionModule.plainMapper();
    try {
      return switch (param.getProvider()) {
        case DINGTALK -> {
          DingTalkConfig config =
              objectMapper.convertValue(param.getConfig(), DingTalkConfig.class);
          yield new DingTalkConfigValidator().validate(config);
        }
        case FEISHU -> {
          FeiShuConfig config = objectMapper.convertValue(param.getConfig(), FeiShuConfig.class);
          yield new FeiShuConfigValidator().validate(config);
        }
        default ->
            throw new BrainIdException(
                Messages.get("error.mgt.identity_source.validator_unsupported"));
      };
    } catch (JacksonException e) {
      throw new BrainIdException(
          Messages.get("error.mgt.identity_source.validate_failed"), e);
    }
  }

  private final IdentitySourceConverter identitySourceConverter;

  private final IdentitySourceRepository identitySourceRepository;
}
