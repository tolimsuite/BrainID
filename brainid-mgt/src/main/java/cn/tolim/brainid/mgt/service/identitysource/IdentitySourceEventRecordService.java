package cn.tolim.brainid.mgt.service.identitysource;

import cn.tolim.brainid.mgt.pojo.query.identity.IdentitySourceEventRecordListQuery;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceEventRecordListResult;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;

public interface IdentitySourceEventRecordService {

  Page<IdentitySourceEventRecordListResult> getIdentitySourceEventRecordList(
      IdentitySourceEventRecordListQuery query, PageModel pageModel);
}
