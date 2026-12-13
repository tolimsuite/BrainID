package cn.tolim.brainid.mgt.converter.identitysource;

import static cn.tolim.brainid.communal.constant.SynchronizerConstants.EVENT_RECEIVE_PATH;
import static cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity.NAME_FIELD_NAME;
import static cn.tolim.brainid.support.constant.BrainIdConstants.PATH_SEPARATOR;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;

import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceProvider;
import cn.tolim.brainid.communal.exception.IdentitySourceProviderNotSupportedException;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptionModule;
import cn.tolim.brainid.core.context.ContextService;
import cn.tolim.brainid.identitysource.core.IdentitySourceConfig;
import cn.tolim.brainid.identitysource.dingtalk.DingTalkConfig;
import cn.tolim.brainid.identitysource.feishu.FeiShuConfig;
import cn.tolim.brainid.mgt.pojo.query.identity.IdentitySourceListQuery;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceConfigGetResult;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceGetResult;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceListResult;
import cn.tolim.brainid.mgt.pojo.save.identitysource.IdentitySourceConfigSaveParam;
import cn.tolim.brainid.mgt.pojo.save.identitysource.IdentitySourceCreateParam;
import cn.tolim.brainid.mgt.pojo.update.identity.IdentitySourceUpdateParam;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.util.BeanUtils;
import cn.tolim.brainid.support.validation.ValidationHelp;
import jakarta.persistence.criteria.Predicate;
import jakarta.validation.ConstraintViolationException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.apache.commons.lang3.RandomStringUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class IdentitySourceConverter {

  private static final String CALLBACK_URL = "callbackUrl";
  private static final ObjectMapper SERIALIZE_MAPPER =
      EncryptionModule.serializerEncryptWithDefaultTyping();

  private static final ObjectMapper PARSE_MAPPER =
      EncryptionModule.deserializerDecryptWithDefaultTyping();
  private static final ObjectMapper CONFIG_MAPPER = EncryptionModule.plainMapper();

  public Page<IdentitySourceListResult> entityConverterToIdentitySourceListResult(
      org.springframework.data.domain.Page<IdentitySourceEntity> values) {
    Page<IdentitySourceListResult> result = new Page<>();
    if (!CollectionUtils.isEmpty(values.getContent())) {
      ArrayList<IdentitySourceListResult> list = new ArrayList<>();
      for (IdentitySourceEntity entity : values.getContent()) {
        list.add(entityConverterToIdentitySourceListResult(entity));
      }
      result.setPagination(
          Page.Pagination.builder()
              .total(values.getTotalElements())
              .totalPages(values.getTotalPages())
              .current(values.getPageable().getPageNumber() + 1)
              .build());
      result.setList(list);
    }
    return result;
  }

  public IdentitySourceListResult entityConverterToIdentitySourceListResult(
      IdentitySourceEntity value) {
    if (value == null) {
      return null;
    }
    IdentitySourceListResult result = new IdentitySourceListResult();
    result.setId(String.valueOf(value.getId()));
    result.setName(value.getName());
    result.setProvider(value.getProvider() == null ? null : value.getProvider().getCode());
    result.setDesc(value.getProvider() == null ? null : value.getProvider().getDesc());
    result.setRemark(value.getRemark());
    result.setEnabled(value.getEnabled());
    return result;
  }

  public IdentitySourceEntity createParamConverterToEntity(IdentitySourceCreateParam param) {
    IdentitySourceEntity entity = new IdentitySourceEntity();
    entity.setName(param.getName());
    entity.setProvider(param.getProvider());
    entity.setCode(RandomStringUtils.secure().nextAlphanumeric(32).toLowerCase());
    entity.setConfigured(Boolean.FALSE);
    entity.setEnabled(Boolean.TRUE);
    return entity;
  }

  public IdentitySourceGetResult entityConverterToIdentitySourceGetResult(
      IdentitySourceEntity entity) {
    if (entity == null) {
      return null;
    }
    IdentitySourceGetResult result = new IdentitySourceGetResult();
    result.setId(String.valueOf(entity.getId()));
    result.setName(entity.getName());
    result.setCode(entity.getCode());
    result.setCreateTime(entity.getCreateTime());
    result.setProvider(entity.getProvider());
    result.setEnabled(entity.getEnabled());
    result.setConfigured(entity.getConfigured());
    result.setRemark(entity.getRemark());
    return result;
  }

  public IdentitySourceEntity updateParamConverterToEntity(IdentitySourceUpdateParam param) {
    IdentitySourceEntity entity = new IdentitySourceEntity();
    entity.setId(param.getId());
    entity.setName(param.getName());
    entity.setRemark(param.getRemark());
    return entity;
  }

  public IdentitySourceEntity saveConfigParamConverterToEntity(
      IdentitySourceConfigSaveParam param) {
    IdentitySourceEntity entity = new IdentitySourceEntity();
    entity.setId(param.getId());
    entity.setStrategyConfig(param.getStrategyConfig());
    entity.setJobConfig(param.getJobConfig());
    entity.setConfigured(Boolean.TRUE);
    return entity;
  }

  public IdentitySourceEntity saveConfigParamConverterToEntity(
      IdentitySourceConfigSaveParam param, IdentitySourceProvider provider) {
    ValidationHelp.ValidationResult<?> validationResult;
    IdentitySourceConfig clientConfig;
    try {
      switch (provider) {
        case DINGTALK ->
            clientConfig = CONFIG_MAPPER.convertValue(param.getBasicConfig(), DingTalkConfig.class);
        case FEISHU ->
            clientConfig = CONFIG_MAPPER.convertValue(param.getBasicConfig(), FeiShuConfig.class);
        default -> throw new IdentitySourceProviderNotSupportedException();
      }
      if (Objects.isNull(clientConfig)) {
        throw new BrainIdException(
            Messages.get("error.mgt.identity_source.config_required"));
      }
      validationResult = ValidationHelp.validateEntity(clientConfig);
      if (validationResult.isHasErrors()) {
        throw new ConstraintViolationException(validationResult.getConstraintViolations());
      }
      IdentitySourceEntity source = saveConfigParamConverterToEntity(param);
      source.setBasicConfig(SERIALIZE_MAPPER.writeValueAsString(clientConfig));
      return source;
    } catch (JacksonException e) {
      throw new BrainIdException(
          Messages.get("error.mgt.identity_source.serialize_failed"), e);
    }
  }

  public Specification<IdentitySourceEntity> queryIdentitySourceListParamConvertToPredicate(
      IdentitySourceListQuery listQuery) {
    return (root, query, cb) -> {
      List<Predicate> predicates = new ArrayList<>();
      if (StringUtils.isNotBlank(listQuery.getName())) {
        predicates.add(cb.like(root.get(NAME_FIELD_NAME), "%" + listQuery.getName() + "%"));
      }
      query.where(predicates.toArray(new Predicate[0]));
      query.orderBy(cb.desc(root.get(LAST_MODIFIED_TIME)));
      return query.getRestriction();
    };
  }

  public IdentitySourceConfigGetResult entityConverterToIdentitySourceConfigGetResult(
      IdentitySourceEntity entity) {
    if (entity == null) {
      return null;
    }
    IdentitySourceConfigGetResult result = new IdentitySourceConfigGetResult();
    result.setId(String.valueOf(entity.getId()));
    result.setConfigured(entity.getConfigured());
    result.setJobConfig(entity.getJobConfig());
    result.setStrategyConfig(entity.getStrategyConfig());
    try {
      Map<String, Object> value = new HashMap<>(16);
      value.put(
          CALLBACK_URL,
          ContextService.getMgtPublicBaseUrl()
              + EVENT_RECEIVE_PATH
              + PATH_SEPARATOR
              + entity.getCode());
      if (!Objects.isNull(entity.getBasicConfig())) {
        IdentitySourceConfig config;
        switch (entity.getProvider()) {
          case DINGTALK ->
              config = PARSE_MAPPER.readValue(entity.getBasicConfig(), DingTalkConfig.class);
          case FEISHU ->
              config = PARSE_MAPPER.readValue(entity.getBasicConfig(), FeiShuConfig.class);
          default -> throw new IdentitySourceProviderNotSupportedException();
        }
        value.putAll(BeanUtils.beanToMap(config));
      }
      result.setBasicConfig(value);
    } catch (JacksonException e) {
      throw new BrainIdException(
          Messages.get("error.mgt.identity_source.parse_failed"), e);
    }
    return result;
  }
}
