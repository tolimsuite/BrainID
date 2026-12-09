package cn.tolim.brainid.mgt.service.identitysource.impl;

import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEventRecordEntity;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceEventRecordRepository;
import cn.tolim.brainid.mgt.converter.identitysource.IdentitySourceEventRecordConverter;
import cn.tolim.brainid.mgt.pojo.query.identity.IdentitySourceEventRecordListQuery;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceEventRecordListResult;
import cn.tolim.brainid.mgt.service.identitysource.IdentitySourceEventRecordService;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class IdentitySourceEventRecordServiceImpl implements IdentitySourceEventRecordService {

  @Override
  public Page<IdentitySourceEventRecordListResult> getIdentitySourceEventRecordList(
      IdentitySourceEventRecordListQuery query, PageModel pageModel) {

    Specification<IdentitySourceEventRecordEntity> specification =
        identitySourceEventRecordConverter
            .queryIdentitySourceEventRecordListQueryConvertToSpecification(query);

    org.springframework.data.domain.Page<IdentitySourceEventRecordEntity> list =
        identitySourceEventRecordRepository.findAll(
            specification, PageRequest.of(pageModel.getCurrent(), pageModel.getPageSize()));
    return identitySourceEventRecordConverter.entityConvertToIdentitySourceSyncRecordListResult(
        list);
  }

  private final IdentitySourceEventRecordRepository identitySourceEventRecordRepository;

  private final IdentitySourceEventRecordConverter identitySourceEventRecordConverter;
}
