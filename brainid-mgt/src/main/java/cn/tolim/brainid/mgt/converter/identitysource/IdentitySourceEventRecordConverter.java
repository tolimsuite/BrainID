package cn.tolim.brainid.mgt.converter.identitysource;

import static cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEventRecordEntity.ACTION_TYPE_FIELD_NAME;
import static cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEventRecordEntity.IDENTITY_SOURCE_ID_FIELD_NAME;
import static cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEventRecordEntity.OBJECT_TYPE_FIELD_NAME;
import static cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEventRecordEntity.STATUS_FIELD_NAME;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;

import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEventRecordEntity;
import cn.tolim.brainid.mgt.pojo.query.identity.IdentitySourceEventRecordListQuery;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceEventRecordListResult;
import cn.tolim.brainid.support.repository.page.domain.Page;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

@Component
public class IdentitySourceEventRecordConverter {

  public Specification<IdentitySourceEventRecordEntity>
      queryIdentitySourceEventRecordListQueryConvertToSpecification(
          IdentitySourceEventRecordListQuery listQuery) {
    return (root, query, criteriaBuilder) -> {
      List<Predicate> predicates = new ArrayList<>();
      predicates.add(
          criteriaBuilder.equal(
              root.get(IDENTITY_SOURCE_ID_FIELD_NAME), listQuery.getIdentitySourceId()));
      if (Objects.nonNull(listQuery.getActionType())) {
        predicates.add(
            criteriaBuilder.equal(root.get(ACTION_TYPE_FIELD_NAME), listQuery.getActionType()));
      }
      if (Objects.nonNull(listQuery.getObjectType())) {
        predicates.add(
            criteriaBuilder.equal(root.get(OBJECT_TYPE_FIELD_NAME), listQuery.getObjectType()));
      }
      if (Objects.nonNull(listQuery.getStatus())) {
        predicates.add(criteriaBuilder.equal(root.get(STATUS_FIELD_NAME), listQuery.getStatus()));
      }
      query.where(predicates.toArray(new Predicate[0]));
      query.orderBy(criteriaBuilder.desc(root.get(LAST_MODIFIED_TIME)));
      return query.getRestriction();
    };
  }

  public Page<IdentitySourceEventRecordListResult>
      entityConvertToIdentitySourceSyncRecordListResult(
          org.springframework.data.domain.Page<IdentitySourceEventRecordEntity> page) {
    Page<IdentitySourceEventRecordListResult> result = new Page<>();
    if (!CollectionUtils.isEmpty(page.getContent())) {
      List<IdentitySourceEventRecordListResult> list = new ArrayList<>();
      for (IdentitySourceEventRecordEntity entity : page.getContent()) {
        list.add(entityConvertToIdentitySourceSyncRecordListResult(entity));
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

  public IdentitySourceEventRecordListResult entityConvertToIdentitySourceSyncRecordListResult(
      IdentitySourceEventRecordEntity entity) {
    if (entity == null) {
      return null;
    }
    IdentitySourceEventRecordListResult result = new IdentitySourceEventRecordListResult();
    result.setId(entity.getId());
    result.setActionType(entity.getActionType());
    result.setObjectId(entity.getObjectId());
    result.setObjectName(entity.getObjectName());
    result.setObjectType(entity.getObjectType());
    result.setEventTime(entity.getEventTime());
    result.setStatus(entity.getStatus());
    return result;
  }
}
