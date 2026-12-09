package cn.tolim.brainid.mgt.service.identitysource;

import cn.tolim.brainid.mgt.pojo.query.identity.IdentitySourceSyncHistoryListQuery;
import cn.tolim.brainid.mgt.pojo.query.identity.IdentitySourceSyncRecordListQuery;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceSyncHistoryListResult;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceSyncRecordListResult;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;

public interface IdentitySourceSyncService {

  void executeIdentitySourceSync(String id);

  Page<IdentitySourceSyncHistoryListResult> getIdentitySourceSyncHistoryList(
      IdentitySourceSyncHistoryListQuery query, PageModel pageModel);

  Page<IdentitySourceSyncRecordListResult> getIdentitySourceSyncRecordList(
      IdentitySourceSyncRecordListQuery query, PageModel pageModel);
}
