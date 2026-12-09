package cn.tolim.brainid.audit.service;

import cn.tolim.brainid.audit.endpoint.pojo.AuditListQuery;
import cn.tolim.brainid.audit.endpoint.pojo.AuditListResult;
import cn.tolim.brainid.audit.endpoint.pojo.DictResult;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import java.util.List;

public interface AuditService {

  Page<AuditListResult> getAuditList(AuditListQuery query, PageModel pageModel);

  List<DictResult> getAuditDict(String userType);
}
