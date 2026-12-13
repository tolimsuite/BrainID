package cn.tolim.brainid.mgt.converter.authn;

import static cn.tolim.brainid.authentication.core.IdentityProviderType.DINGTALK_OAUTH;
import static cn.tolim.brainid.authentication.core.IdentityProviderType.FEISHU_OAUTH;
import static cn.tolim.brainid.communal.entity.authn.IdentityProviderEntity.CATEGORY_FIELD_NAME;
import static cn.tolim.brainid.communal.entity.authn.IdentityProviderEntity.NAME_FIELD_NAME;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;

import cn.tolim.brainid.authentication.core.IdentityProviderCategory;
import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.authentication.core.client.IdentityProviderConfig;
import cn.tolim.brainid.authentication.dingtalk.DingTalkIdentityProviderOAuth2Config;
import cn.tolim.brainid.authentication.feishu.FeiShuIdentityProviderOAuth2Config;
import cn.tolim.brainid.communal.entity.authn.IdentityProviderEntity;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptionModule;
import cn.tolim.brainid.core.context.ContextService;
import cn.tolim.brainid.mgt.pojo.query.authn.IdentityProviderListQuery;
import cn.tolim.brainid.mgt.pojo.result.authn.IdentityProviderListResult;
import cn.tolim.brainid.mgt.pojo.result.authn.IdentityProviderResult;
import cn.tolim.brainid.mgt.pojo.save.authn.IdentityProviderCreateParam;
import cn.tolim.brainid.mgt.pojo.update.authn.IdpUpdateParam;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.validation.ValidationHelp;
import jakarta.persistence.criteria.Predicate;
import jakarta.validation.ConstraintViolationException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.apache.commons.lang3.RandomStringUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@Component
public class IdentityProviderConverter {

  private static final ObjectMapper OBJECT_MAPPER = EncryptionModule.defaultTypingMapper();
  private static final JsonMapper PLAIN_MAPPER = JsonMapper.builder().build();

  public Page<IdentityProviderListResult> entityConverterToIdentityProviderResult(
      org.springframework.data.domain.Page<IdentityProviderEntity> values) {
    Page<IdentityProviderListResult> result = new Page<>();
    ArrayList<IdentityProviderListResult> list = new ArrayList<>();
    for (IdentityProviderEntity entity : values.getContent()) {
      list.add(entityConverterToIdentityProviderResult(entity));
    }
    result.setPagination(
        Page.Pagination.builder()
            .total(values.getTotalElements())
            .totalPages(values.getTotalPages())
            .current(values.getPageable().getPageNumber() + 1)
            .build());
    result.setList(list);
    return result;
  }

  public IdentityProviderListResult entityConverterToIdentityProviderResult(
      IdentityProviderEntity entity) {
    if (entity == null) {
      return null;
    }
    IdentityProviderListResult result = new IdentityProviderListResult();
    result.setId(String.valueOf(entity.getId()));
    result.setName(entity.getName());
    result.setType(entity.getType());
    result.setEnabled(entity.getEnabled());
    result.setRemark(entity.getRemark());
    result.setDesc(IdentityProviderType.getIdentityProviderType(entity.getType()).desc());
    return result;
  }

  public IdentityProviderEntity identityProviderCreateParamConverterToEntity(
      IdentityProviderCreateParam param) {
    if (param == null) {
      return null;
    }
    IdentityProviderCategory category = IdentityProviderCategory.getType(param.getCategory());
    if (category.getProviders().stream()
        .map(IdentityProviderType::value)
        .noneMatch(value -> value.equals(param.getType()))) {
      throw new BrainIdException(
          Messages.get("error.mgt.identity_provider.type_category_mismatch"));
    }
    try {
      IdentityProviderConfig config = getIdentityProviderConfig(param.getType(), param.getConfig());
      IdentityProviderEntity entity = new IdentityProviderEntity();
      entity.setName(param.getName());
      entity.setCode(RandomStringUtils.secure().nextAlphanumeric(32).toLowerCase());
      entity.setType(param.getType());
      entity.setCategory(param.getCategory());
      entity.setDisplayed(param.getDisplayed());
      entity.setEnabled(Boolean.TRUE);
      entity.setRemark(param.getRemark());
      entity.setConfig(OBJECT_MAPPER.writeValueAsString(config));
      return entity;
    } catch (JacksonException e) {
      throw new BrainIdException(
          Messages.get("error.mgt.identity_provider.serialize_failed"), e);
    }
  }

  public IdentityProviderResult entityConverterToIdentityProviderDetailResult(
      IdentityProviderEntity entity) {
    if (entity == null) {
      return null;
    }
    IdentityProviderResult result = new IdentityProviderResult();
    if (entity.getId() != null) {
      result.setId(String.valueOf(entity.getId()));
    }
    result.setType(entity.getType());
    result.setDisplayed(entity.getDisplayed());
    result.setName(entity.getName());
    result.setRemark(entity.getRemark());
    result.setRedirectUri(
        ContextService.getPortalPublicBaseUrl()
            + IdentityProviderType.getIdentityProviderType(entity.getType()).getLoginPathPrefix()
            + "/"
            + entity.getCode());
    try {
      result.setConfig(OBJECT_MAPPER.readValue(entity.getConfig(), IdentityProviderConfig.class));
    } catch (JacksonException e) {
      throw new BrainIdException(
          Messages.get("error.mgt.identity_provider.parse_failed"), e);
    }
    return result;
  }

  public Specification<IdentityProviderEntity> queryIdentityProviderListParamConvertToSpecification(
      IdentityProviderListQuery listQuery) {
    return (root, query, cb) -> {
      List<Predicate> predicates = new ArrayList<>();
      if (StringUtils.isNotBlank(listQuery.getName())) {
        predicates.add(cb.like(root.get(NAME_FIELD_NAME), "%" + listQuery.getName() + "%"));
      }
      if (Objects.nonNull(listQuery.getCategory())) {
        predicates.add(cb.equal(root.get(CATEGORY_FIELD_NAME), listQuery.getCategory()));
      }
      query.where(predicates.toArray(new Predicate[0]));
      query.orderBy(cb.desc(root.get(LAST_MODIFIED_TIME)));
      return query.getRestriction();
    };
  }

  public IdentityProviderEntity identityProviderUpdateParamConverterToEntity(IdpUpdateParam param) {
    if (param == null) {
      return null;
    }
    IdentityProviderConfig config = getIdentityProviderConfig(param.getType(), param.getConfig());
    try {
      IdentityProviderEntity entity = new IdentityProviderEntity();
      entity.setName(param.getName());
      entity.setType(param.getType());
      entity.setDisplayed(param.getDisplayed());
      entity.setRemark(param.getRemark());
      entity.setConfig(OBJECT_MAPPER.writeValueAsString(config));
      return entity;
    } catch (JacksonException e) {
      throw new BrainIdException(
          Messages.get("error.mgt.identity_provider.serialize_failed"), e);
    }
  }

  public IdentityProviderConfig getIdentityProviderConfig(String type, Map<String, Object> config) {
    IdentityProviderConfig identityProviderConfig;
    if (DINGTALK_OAUTH.value().equals(type)) {
      identityProviderConfig =
          PLAIN_MAPPER.convertValue(config, DingTalkIdentityProviderOAuth2Config.class);
    } else if (FEISHU_OAUTH.value().equals(type)) {
      identityProviderConfig =
          PLAIN_MAPPER.convertValue(config, FeiShuIdentityProviderOAuth2Config.class);
    } else {
      throw new BrainIdException(Messages.get("error.mgt.identity_provider.unsupported"));
    }
    ValidationHelp.ValidationResult<?> validationResult =
        ValidationHelp.validateEntity(identityProviderConfig);
    if (validationResult.isHasErrors()) {
      throw new ConstraintViolationException(validationResult.getConstraintViolations());
    }
    return identityProviderConfig;
  }
}
