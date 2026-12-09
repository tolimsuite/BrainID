package cn.tolim.brainid.mgt.converter.account;

import static cn.tolim.brainid.communal.entity.account.UserGroupEntity.CODE_FIELD_NAME;
import static cn.tolim.brainid.communal.entity.account.UserGroupEntity.NAME_FIELD_NAME;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;

import cn.tolim.brainid.communal.entity.account.UserGroupEntity;
import cn.tolim.brainid.communal.entity.account.po.UserPO;
import cn.tolim.brainid.mgt.pojo.query.account.UserGroupListQuery;
import cn.tolim.brainid.mgt.pojo.result.account.UserGroupListResult;
import cn.tolim.brainid.mgt.pojo.result.account.UserGroupMemberListResult;
import cn.tolim.brainid.mgt.pojo.result.account.UserGroupResult;
import cn.tolim.brainid.mgt.pojo.save.account.UserGroupCreateParam;
import cn.tolim.brainid.mgt.pojo.update.account.UserGroupUpdateParam;
import cn.tolim.brainid.support.repository.page.domain.Page;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

@Component
public class UserGroupConverter {

  public Page<UserGroupListResult> userGroupEntityConvertToUserGroupResult(
      org.springframework.data.domain.Page<UserGroupEntity> page) {
    Page<UserGroupListResult> result = new Page<>();
    if (!CollectionUtils.isEmpty(page.getContent())) {
      List<UserGroupListResult> list = new ArrayList<>();
      for (UserGroupEntity user : page.getContent()) {
        list.add(entityConvertToUserGroupPaginationResult(user));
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

  public Page<UserGroupMemberListResult> userPoConvertToGroupMemberListResult(
      org.springframework.data.domain.Page<UserPO> users) {
    Page<UserGroupMemberListResult> page = new Page<>();
    List<UserGroupMemberListResult> list = new ArrayList<>();
    for (UserPO entity : users.getContent()) {
      list.add(userPoConvertToGroupMemberListResult(entity));
    }
    page.setList(list);
    page.setPagination(
        Page.Pagination.builder()
            .total(users.getTotalElements())
            .totalPages(users.getTotalPages())
            .current(users.getPageable().getPageNumber() + 1)
            .build());
    return page;
  }

  public UserGroupListResult entityConvertToUserGroupPaginationResult(UserGroupEntity entity) {
    if (entity == null) {
      return null;
    }
    UserGroupListResult result = new UserGroupListResult();
    result.setId(entity.getId());
    result.setName(entity.getName());
    result.setCode(entity.getCode());
    result.setRemark(entity.getRemark());
    result.setCreateTime(entity.getCreateTime());
    return result;
  }

  public UserGroupEntity userGroupCreateParamConvertToEntity(UserGroupCreateParam param) {
    UserGroupEntity entity = new UserGroupEntity();
    entity.setName(param.getName());
    entity.setCode(param.getCode());
    entity.setRemark(param.getRemark());
    return entity;
  }

  public UserGroupEntity userGroupUpdateParamConvertToEntity(UserGroupUpdateParam param) {
    UserGroupEntity entity = new UserGroupEntity();
    entity.setId(param.getId());
    entity.setName(param.getName());
    entity.setCode(param.getCode());
    entity.setRemark(param.getRemark());
    return entity;
  }

  public UserGroupMemberListResult userPoConvertToGroupMemberListResult(UserPO user) {
    if (user == null) {
      return null;
    }
    UserGroupMemberListResult result = new UserGroupMemberListResult();
    result.setId(user.getId());
    result.setUsername(user.getUsername());
    result.setFullName(user.getFullName());
    result.setEmail(user.getEmail());
    result.setPhone(user.getPhone());
    result.setAvatar(user.getAvatar());
    result.setOrgDisplayPath(user.getOrgDisplayPath());
    return result;
  }

  public Specification<UserGroupEntity> queryUserGroupListParamConvertToSpecification(
      UserGroupListQuery listQuery) {
    return (root, query, cb) -> {
      List<Predicate> predicates = new ArrayList<>();
      if (StringUtils.isNotBlank(listQuery.getName())) {
        predicates.add(cb.like(root.get(NAME_FIELD_NAME), listQuery.getName()));
      }
      if (StringUtils.isNotBlank(listQuery.getCode())) {
        predicates.add(cb.like(root.get(CODE_FIELD_NAME), listQuery.getCode()));
      }
      query.where(predicates.toArray(new Predicate[0]));
      query.orderBy(cb.desc(root.get(LAST_MODIFIED_TIME)));
      return query.getRestriction();
    };
  }

  public UserGroupResult entityConvertToUserGroupResult(UserGroupEntity entity) {
    if (entity == null) {
      return null;
    }
    UserGroupResult result = new UserGroupResult();
    result.setId(entity.getId());
    result.setName(entity.getName());
    result.setCode(entity.getCode());
    result.setRemark(entity.getRemark());
    result.setCreateTime(entity.getCreateTime());
    return result;
  }
}
