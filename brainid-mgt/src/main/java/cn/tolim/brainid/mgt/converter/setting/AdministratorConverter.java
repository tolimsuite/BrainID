package cn.tolim.brainid.mgt.converter.setting;

import static cn.tolim.brainid.communal.entity.account.UserEntity.EMAIL_FIELD_NAME;
import static cn.tolim.brainid.communal.entity.account.UserEntity.PHONE_FIELD_NAME;
import static cn.tolim.brainid.communal.entity.account.UserEntity.USERNAME_FIELD_NAME;
import static cn.tolim.brainid.communal.entity.account.UserEntity.USER_TYPE_FIELD_NAME;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;
import static cn.tolim.brainid.support.util.PhoneUtils.getPhoneAreaCode;
import static cn.tolim.brainid.support.util.PhoneUtils.getPhoneNumber;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.mgt.pojo.query.setting.AdministratorListQuery;
import cn.tolim.brainid.mgt.pojo.result.setting.AdministratorListResult;
import cn.tolim.brainid.mgt.pojo.result.setting.AdministratorResult;
import cn.tolim.brainid.mgt.pojo.save.setting.AdministratorCreateParam;
import cn.tolim.brainid.mgt.pojo.update.setting.AdministratorUpdateParam;
import cn.tolim.brainid.support.constant.BrainIdConstants;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.security.userdetails.DataOrigin;
import cn.tolim.brainid.support.security.userdetails.UserType;
import cn.tolim.brainid.support.util.BeanUtils;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

@Component
public class AdministratorConverter {

  public Page<AdministratorListResult> entityConvertToAdministratorPaginationResult(
      org.springframework.data.domain.Page<UserEntity> page) {
    Page<AdministratorListResult> result = new Page<>();
    if (!CollectionUtils.isEmpty(page.getContent())) {
      List<AdministratorListResult> list = new ArrayList<>();
      for (UserEntity user : page.getContent()) {
        AdministratorListResult convert = entityConvertToAdministratorPaginationResult(user);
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

  public AdministratorListResult entityConvertToAdministratorPaginationResult(UserEntity entity) {
    if (entity == null) {
      return null;
    }
    AdministratorListResult result = new AdministratorListResult();
    result.setId(entity.getId());
    result.setUsername(entity.getUsername());
    result.setEmail(entity.getEmail());
    result.setPhone(entity.getPhone());
    result.setAvatar(StringUtils.defaultString(entity.getAvatar()));
    result.setStatus(entity.getStatus() == null ? null : entity.getStatus().getCode());
    result.setPhoneVerified(entity.getPhoneVerified());
    result.setEmailVerified(Boolean.TRUE.equals(entity.getEmailVerified()));
    result.setAuthTotal(entity.getAuthTotal() == null ? 0L : entity.getAuthTotal());
    result.setLastAuthIp(entity.getLastAuthIp());
    result.setLastAuthTime(entity.getLastAuthTime());
    result.setUpdateTime(entity.getUpdateTime());
    result.setRemark(entity.getRemark());
    result.setInitialized(
        BrainIdConstants.DEFAULT_ADMIN_USERNAME.equalsIgnoreCase(entity.getUsername()));
    return result;
  }

  public AdministratorResult entityConvertToAdministratorDetailsResult(UserEntity entity) {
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
    result.setInitialized(
        BrainIdConstants.DEFAULT_ADMIN_USERNAME.equalsIgnoreCase(entity.getUsername()));
    result.setRemark(entity.getRemark());
    return result;
  }

  public UserEntity administratorCreateParamConvertToEntity(AdministratorCreateParam param) {
    if (param == null) {
      return null;
    }
    UserEntity entity = new UserEntity();
    entity.setRemark(param.getRemark());
    entity.setUsername(param.getUsername());
    entity.setUserType(UserType.ADMIN);
    entity.setDataOrigin(DataOrigin.INPUT.getType());
    if (StringUtils.isNotEmpty(param.getEmail())) {
      entity.setEmail(param.getEmail());
      entity.setEmailVerified(Boolean.TRUE);
    }
    if (StringUtils.isNotEmpty(param.getPhone())) {
      entity.setPhone(getPhoneNumber(param.getPhone()));
      entity.setPhoneVerified(Boolean.TRUE);
      entity.setPhoneAreaCode(getPhoneAreaCode(param.getPhone()));
    }
    entity.setStatus(UserStatus.ENABLED);
    entity.setAuthTotal(0L);
    entity.setLastUpdatePasswordTime(LocalDateTime.now());
    entity.setPassword(
        ApplicationContextHelp.getBean(PasswordEncoder.class).encode(param.getPassword()));
    return entity;
  }

  public UserEntity administratorUpdateParamConvertToEntity(
      AdministratorUpdateParam param, UserEntity target) {
    if (param == null) {
      return null;
    }
    UserEntity entity = new UserEntity();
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

  public Specification<UserEntity> queryAdministratorListParamConvertToSpecification(
      AdministratorListQuery listQuery) {
    return (root, query, criteriaBuilder) -> {
      List<Predicate> predicates = new ArrayList<>();
      predicates.add(
          criteriaBuilder.equal(
              root.get(USER_TYPE_FIELD_NAME), UserType.ADMIN.getType()));
      if (StringUtils.isNotBlank(listQuery.getUsername())) {
        predicates.add(
            criteriaBuilder.like(
                root.get(USERNAME_FIELD_NAME), "%" + listQuery.getUsername() + "%"));
      }
      if (StringUtils.isNotBlank(listQuery.getPhone())) {
        predicates.add(
            criteriaBuilder.like(root.get(PHONE_FIELD_NAME), "%" + listQuery.getPhone() + "%"));
      }
      if (StringUtils.isNotBlank(listQuery.getEmail())) {
        predicates.add(
            criteriaBuilder.like(root.get(EMAIL_FIELD_NAME), "%" + listQuery.getEmail() + "%"));
      }
      query.where(predicates.toArray(new Predicate[0]));
      query.orderBy(criteriaBuilder.desc(root.get(LAST_MODIFIED_TIME)));
      return query.getRestriction();
    };
  }
}
