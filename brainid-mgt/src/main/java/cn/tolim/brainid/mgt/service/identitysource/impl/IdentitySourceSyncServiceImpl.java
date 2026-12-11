package cn.tolim.brainid.mgt.service.identitysource.impl;

import static cn.tolim.brainid.audit.enums.TargetType.IDENTITY_SOURCE;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceSyncHistoryEntity;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceSyncRecordEntity;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncHistoryRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncRecordRepository;
import cn.tolim.brainid.identitysource.core.event.IdentitySourceEventUtils;
import cn.tolim.brainid.identitysource.core.exception.IdentitySourceNotExistException;
import cn.tolim.brainid.mgt.converter.identitysource.IdentitySourceSyncConverter;
import cn.tolim.brainid.mgt.pojo.query.identity.IdentitySourceSyncHistoryListQuery;
import cn.tolim.brainid.mgt.pojo.query.identity.IdentitySourceSyncRecordListQuery;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceSyncHistoryListResult;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceSyncRecordListResult;
import cn.tolim.brainid.mgt.service.identitysource.IdentitySourceService;
import cn.tolim.brainid.mgt.service.identitysource.IdentitySourceSyncService;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import java.util.Objects;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@AllArgsConstructor
public class IdentitySourceSyncServiceImpl implements IdentitySourceSyncService {

  @Override
  public Page<IdentitySourceSyncHistoryListResult> getIdentitySourceSyncHistoryList(
      IdentitySourceSyncHistoryListQuery query, PageModel pageModel) {

    Specification<IdentitySourceSyncHistoryEntity> specification =
        identitySourceSyncConverter.queryIdentitySourceSyncHistoryListQueryConvertToSpecification(
            query);
    PageRequest request = PageRequest.of(pageModel.getCurrent(), pageModel.getPageSize());

    org.springframework.data.domain.Page<IdentitySourceSyncHistoryEntity> list =
        identitySourceSyncHistoryRepository.findAll(specification, request);
    return identitySourceSyncConverter.entityConvertToIdentitySourceSyncHistoryListResult(list);
  }

  @Override
  public Page<IdentitySourceSyncRecordListResult> getIdentitySourceSyncRecordList(
      IdentitySourceSyncRecordListQuery query, PageModel pageModel) {

    Specification<IdentitySourceSyncRecordEntity> specification =
        identitySourceSyncConverter.queryIdentitySourceSyncRecordListQueryConvertToSpecification(
            query);

    PageRequest request = PageRequest.of(pageModel.getCurrent(), pageModel.getPageSize());

    org.springframework.data.domain.Page<IdentitySourceSyncRecordEntity> list =
        identitySourceSyncRecordRepository.findAll(specification, request);
    return identitySourceSyncConverter.entityConvertToIdentitySourceSyncRecordListResult(list);
  }

  @Override
  public void executeIdentitySourceSync(String id) {
    IdentitySourceEntity entity = identitySourceService.getIdentitySource(id);
    AuditContext.setTarget(
        Target.builder().id(id).name(entity.getName()).type(IDENTITY_SOURCE).build());
    if (!ObjectUtils.isEmpty(entity)) {
      if (Objects.isNull(entity.getBasicConfig())) {
        throw new BrainIdException(
            Messages.get("error.mgt.identity_source.config_incomplete"));
      }
      if (!entity.getEnabled()) {
        throw new BrainIdException(Messages.get("error.mgt.identity_source.disabled"));
      }

      IdentitySourceEventUtils.sync(id);
      return;
    }
    throw new IdentitySourceNotExistException();
  }

  private final IdentitySourceService identitySourceService;

  private final IdentitySourceSyncHistoryRepository identitySourceSyncHistoryRepository;

  private final IdentitySourceSyncRecordRepository identitySourceSyncRecordRepository;

  private final IdentitySourceSyncConverter identitySourceSyncConverter;
}
