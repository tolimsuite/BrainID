package cn.tolim.brainid.mgt.converter.setting;

import static cn.tolim.brainid.communal.entity.setting.AdministratorEntity.EMAIL_FIELD_NAME;
import static cn.tolim.brainid.communal.entity.setting.AdministratorEntity.PHONE_FIELD_NAME;
import static cn.tolim.brainid.communal.entity.setting.AdministratorEntity.USERNAME_FIELD_NAME;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;
import static cn.tolim.brainid.support.util.PhoneUtils.getPhoneAreaCode;
import static cn.tolim.brainid.support.util.PhoneUtils.getPhoneNumber;

import cn.tolim.brainid.communal.entity.setting.AdministratorEntity;
import cn.tolim.brainid.mgt.pojo.query.setting.AdministratorListQuery;
import cn.tolim.brainid.mgt.pojo.result.setting.AdministratorListResult;
import cn.tolim.brainid.mgt.pojo.result.setting.AdministratorResult;
import cn.tolim.brainid.mgt.pojo.save.setting.AdministratorCreateParam;
import cn.tolim.brainid.mgt.pojo.update.setting.AdministratorUpdateParam;
import cn.tolim.brainid.support.constant.BrainIdConstants;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.util.BeanUtils;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

@Component
public class AdministratorConverter {

  public Page<AdministratorListResult> entityConvertToAdministratorPaginationResult(
      org.springframework.data.domain.Page<AdministratorEntity> page) {
    Page<AdministratorListResult> result = new Page<>();
    if (!CollectionUtils.isEmpty(page.getContent())) {
      List<AdministratorListResult> list = new ArrayList<>();
      for (AdministratorEntity user : page.getContent()) {
        AdministratorListResult convert = entityConvertToAdministratorPaginationResult(user);
        if (StringUtils.isEmpty(user.getAvatar())) {
          convert.setAvatar("");
        } else {
          convert.setAvatar(user.getAvatar());
        }
        if (StringUtils.isNotEmpty(convert.getPhone())) {
          convert.setPhone(
              (StringUtils.isNotEmpty(user.getPhoneAreaCode()) ? "+" + user.getPhoneAreaCode() : "")
                  + convert.getPhone());
        }
        list.add(convert);
      }
      result.setPagination(
          Page.Pagination.builder()
              .total(page.getTotalElements())
              .totalPages(page.getTotalPages())
              .current(page.getPageable().getPageNumber() + 1)
              .build());
      result.setList(list);
    }
    return result;
  }

  public AdministratorListResult entityConvertToAdministratorPaginationResult(
      AdministratorEntity entity) {
    if (entity == null) {
      return null;
    }
    AdministratorListResult result = new AdministratorListResult();
    result.setId(entity.getId());
    result.setUsername(entity.getUsername());
    result.setEmail(entity.getEmail());
    result.setPhone(entity.getPhone());
    result.setAvatar(entity.getAvatar());
    result.setStatus(entity.getStatus() == null ? null : entity.getStatus().getCode());
    result.setPhoneVerified(entity.getPhoneVerified());
    result.setEmailVerified(Boolean.TRUE.equals(entity.getEmailVerified()));
    result.setAuthTotal(entity.getAuthTotal() == null ? 0L : entity.getAuthTotal());
    result.setLastAuthIp(entity.getLastAuthIp());
    result.setLastAuthTime(entity.getLastAuthTime());
    result.setUpdateTime(entity.getUpdateTime());
    result.setRemark(entity.getRemark());
    result.setInitialized(entity.getUsername().equals(BrainIdConstants.DEFAULT_ADMIN_USERNAME));
    return result;
  }

  public AdministratorEntity administratorCreateParamConvertToEntity(
      AdministratorCreateParam param) {
    if (param == null) {
      return null;
    }
    AdministratorEntity entity = new AdministratorEntity();
    entity.setRemark(param.getRemark());
    entity.setUsername(param.getUsername());
    if (StringUtils.isNotEmpty(param.getEmail())) {
      entity.setEmail(param.getEmail());
      entity.setEmailVerified(Boolean.TRUE);
    }
    if (StringUtils.isNotEmpty(param.getPhone())) {
      entity.setPhone(getPhoneNumber(param.getPhone()));
      entity.setPhoneVerified(Boolean.TRUE);
      entity.setPhoneAreaCode(getPhoneAreaCode(param.getPhone()));
    }
    entity.setStatus(cn.tolim.brainid.communal.enums.UserStatus.ENABLED);
    entity.setAuthTotal(0L);
    entity.setLastUpdatePasswordTime(LocalDateTime.now());
    entity.setPassword(
        cn.tolim.brainid.support.context.ApplicationContextHelp.getBean(
                org.springframework.security.crypto.password.PasswordEncoder.class)
            .encode(param.getPassword()));
    return entity;
  }

  public AdministratorEntity administratorUpdateParamConvertToEntity(
      AdministratorUpdateParam param, AdministratorEntity target) {
    if (param == null) {
      return null;
    }
    AdministratorEntity entity = new AdministratorEntity();
    entity.setId(param.getId());
    entity.setRemark(param.getRemark());
    if (StringUtils.isNotEmpty(param.getEmail())) {
      entity.setEmail(param.getEmail());
      entity.setEmailVerified(Boolean.TRUE);
    }
    if (StringUtils.isNotEmpty(param.getPhone())) {
      entity.setPhone(getPhoneNumber(param.getPhone()));
      entity.setPhoneVerified(Boolean.TRUE);
      entity.setPhoneAreaCode(getPhoneAreaCode(param.getPhone()));
    }
    entity.setAvatar(param.getAvatar());
    BeanUtils.merge(entity, target, LAST_MODIFIED_TIME, LAST_MODIFIED_BY);
    if (StringUtils.isBlank(entity.getPhone())) {
      target.setPhone(null);
      target.setPhoneVerified(Boolean.FALSE);
      target.setPhoneAreaCode("");
    }
    if (StringUtils.isBlank(entity.getEmail())) {
      target.setEmail("");
      target.setEmailVerified(Boolean.FALSE);
    }
    return target;
  }

  public AdministratorResult entityConvertToAdministratorDetailsResult(AdministratorEntity entity) {
    if (entity == null) {
      return null;
    }
    AdministratorResult result = new AdministratorResult();
    result.setId(entity.getId());
    result.setUsername(entity.getUsername());
    result.setEmail(entity.getEmail());
    result.setPhone(entity.getPhone());
    result.setAvatar(entity.getAvatar());
    result.setStatus(entity.getStatus() == null ? null : entity.getStatus().getCode());
    result.setPhoneVerified(entity.getPhoneVerified());
    result.setEmailVerified(entity.getEmailVerified());
    result.setAuthTotal(entity.getAuthTotal());
    result.setLastAuthIp(entity.getLastAuthIp());
    result.setLastAuthTime(entity.getLastAuthTime());
    result.setInitialized(entity.getUsername().equals(BrainIdConstants.DEFAULT_ADMIN_USERNAME));
    result.setRemark(entity.getRemark());
    return result;
  }

  public Specification<AdministratorEntity> queryAdministratorListParamConvertToSpecification(
      AdministratorListQuery listQuery) {
    return (root, query, criteriaBuilder) -> {
      List<Predicate> predicates = new ArrayList<>();
      if (StringUtils.isNotBlank(listQuery.getUsername())) {
        predicates.add(
            criteriaBuilder.equal(
                root.get(USERNAME_FIELD_NAME), "%" + listQuery.getUsername() + "%"));
      }
      if (StringUtils.isNotBlank(listQuery.getPhone())) {
        predicates.add(criteriaBuilder.equal(root.get(PHONE_FIELD_NAME), listQuery.getUsername()));
      }
      if (StringUtils.isNotBlank(listQuery.getEmail())) {
        predicates.add(criteriaBuilder.equal(root.get(EMAIL_FIELD_NAME), listQuery.getUsername()));
      }
      query.where(predicates.toArray(new Predicate[0]));
      query.orderBy(criteriaBuilder.desc(root.get(LAST_MODIFIED_TIME)));
      return query.getRestriction();
    };
  }
}
