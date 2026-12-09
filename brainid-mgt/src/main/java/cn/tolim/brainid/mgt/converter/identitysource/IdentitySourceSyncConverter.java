package cn.tolim.brainid.mgt.converter.identitysource;

import static cn.tolim.brainid.communal.entity.identitysource.IdentitySourceSyncHistoryEntity.IDENTITY_SOURCE_ID_FIELD_NAME;
import static cn.tolim.brainid.communal.entity.identitysource.IdentitySourceSyncHistoryEntity.OBJECT_TYPE_FIELD_NAME;
import static cn.tolim.brainid.communal.entity.identitysource.IdentitySourceSyncHistoryEntity.STATUS_FIELD_NAME;
import static cn.tolim.brainid.communal.entity.identitysource.IdentitySourceSyncHistoryEntity.TRIGGER_TYPE_FIELD_NAME;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;

import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceSyncHistoryEntity;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceSyncRecordEntity;
import cn.tolim.brainid.mgt.pojo.query.identity.IdentitySourceSyncHistoryListQuery;
import cn.tolim.brainid.mgt.pojo.query.identity.IdentitySourceSyncRecordListQuery;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceSyncHistoryListResult;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceSyncRecordListResult;
import cn.tolim.brainid.support.repository.page.domain.Page;
import jakarta.persistence.criteria.Predicate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

@Component
public class IdentitySourceSyncConverter {

  public Specification<IdentitySourceSyncHistoryEntity>
      queryIdentitySourceSyncHistoryListQueryConvertToSpecification(
          IdentitySourceSyncHistoryListQuery listQuery) {
    return (root, query, criteriaBuilder) -> {
      List<Predicate> predicates = new ArrayList<>();
      predicates.add(
          criteriaBuilder.equal(
              root.get(IDENTITY_SOURCE_ID_FIELD_NAME), listQuery.getIdentitySourceId()));
      if (Objects.nonNull(listQuery.getTriggerType())) {
        predicates.add(
            criteriaBuilder.equal(root.get(TRIGGER_TYPE_FIELD_NAME), listQuery.getTriggerType()));
      }
      if (Objects.nonNull(listQuery.getStatus())) {
        predicates.add(criteriaBuilder.equal(root.get(STATUS_FIELD_NAME), listQuery.getStatus()));
      }
      if (Objects.nonNull(listQuery.getObjectType())) {
        predicates.add(
            criteriaBuilder.equal(root.get(OBJECT_TYPE_FIELD_NAME), listQuery.getObjectType()));
      }
      query.where(predicates.toArray(new Predicate[0]));
      query.orderBy(criteriaBuilder.desc(root.get(LAST_MODIFIED_TIME)));
      return query.getRestriction();
    };
  }

  public Page<IdentitySourceSyncHistoryListResult>
      entityConvertToIdentitySourceSyncHistoryListResult(
          org.springframework.data.domain.Page<IdentitySourceSyncHistoryEntity> page) {
    Page<IdentitySourceSyncHistoryListResult> result = new Page<>();
    if (!CollectionUtils.isEmpty(page.getContent())) {
      List<IdentitySourceSyncHistoryListResult> list = new ArrayList<>();
      for (IdentitySourceSyncHistoryEntity entity : page.getContent()) {
        list.add(entityConvertToIdentitySourceSyncHistoryListResult(entity));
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

  public IdentitySourceSyncHistoryListResult entityConvertToIdentitySourceSyncHistoryListResult(
      IdentitySourceSyncHistoryEntity entity) {
    if (entity == null) {
      return null;
    }
    IdentitySourceSyncHistoryListResult result = new IdentitySourceSyncHistoryListResult();
    if (entity.getId() != null) {
      result.setId(String.valueOf(entity.getId()));
    }
    result.setBatch(entity.getBatch());
    result.setIdentitySourceId(entity.getIdentitySourceId());
    result.setCreatedCount(
        entity.getCreatedCount() == null ? null : String.valueOf(entity.getCreatedCount()));
    result.setUpdatedCount(
        entity.getUpdatedCount() == null ? null : String.valueOf(entity.getUpdatedCount()));
    result.setSkippedCount(
        entity.getSkippedCount() == null ? null : String.valueOf(entity.getSkippedCount()));
    result.setDeletedCount(
        entity.getDeletedCount() == null ? null : String.valueOf(entity.getDeletedCount()));
    result.setStartTime(entity.getStartTime());
    result.setEndTime(entity.getEndTime());
    result.setObjectType(entity.getObjectType());
    result.setTriggerType(entity.getTriggerType());
    if (entity.getStatus() != null) {
      result.setStatus(entity.getStatus().getCode());
    }
    if (entity.getEndTime() != null) {
      result.setSpendTime(
          String.valueOf(
              entity.getEndTime().toInstant(ZoneOffset.of("+8")).getEpochSecond()
                  - entity.getStartTime().toInstant(ZoneOffset.of("+8")).getEpochSecond()));
    }
    return result;
  }

  public Specification<IdentitySourceSyncRecordEntity>
      queryIdentitySourceSyncRecordListQueryConvertToSpecification(
          IdentitySourceSyncRecordListQuery listQuery) {
    return (root, query, criteriaBuilder) -> {
      List<Predicate> predicates = new ArrayList<>();
      if (Objects.nonNull(listQuery.getStatus())) {
        predicates.add(criteriaBuilder.equal(root.get("status"), listQuery.getStatus()));
      }
      if (StringUtils.isNotBlank(listQuery.getSyncHistoryId())) {
        predicates.add(
            criteriaBuilder.equal(root.get("syncHistoryId"), listQuery.getSyncHistoryId()));
      }
      if (Objects.nonNull(listQuery.getObjectType())) {
        predicates.add(criteriaBuilder.equal(root.get("objectType"), listQuery.getObjectType()));
      }
      if (Objects.nonNull(listQuery.getActionType())) {
        predicates.add(criteriaBuilder.equal(root.get("actionType"), listQuery.getActionType()));
      }
      query.where(predicates.toArray(new Predicate[0]));
      query.orderBy(criteriaBuilder.desc(root.get(LAST_MODIFIED_TIME)));
      return query.getRestriction();
    };
  }

  public Page<IdentitySourceSyncRecordListResult> entityConvertToIdentitySourceSyncRecordListResult(
      org.springframework.data.domain.Page<IdentitySourceSyncRecordEntity> page) {
    Page<IdentitySourceSyncRecordListResult> result = new Page<>();
    if (!CollectionUtils.isEmpty(page.getContent())) {
      List<IdentitySourceSyncRecordListResult> list = new ArrayList<>();
      for (IdentitySourceSyncRecordEntity entity : page.getContent()) {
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

  public IdentitySourceSyncRecordListResult entityConvertToIdentitySourceSyncRecordListResult(
      IdentitySourceSyncRecordEntity entity) {
    if (entity == null) {
      return null;
    }
    IdentitySourceSyncRecordListResult result = new IdentitySourceSyncRecordListResult();
    result.setId(entity.getId());
    result.setActionType(entity.getActionType());
    result.setObjectId(entity.getObjectId());
    result.setObjectName(entity.getObjectName());
    result.setObjectType(entity.getObjectType());
    result.setStatus(entity.getStatus() == null ? null : entity.getStatus().getCode());
    result.setDesc(entity.getDesc());
    return result;
  }
}
