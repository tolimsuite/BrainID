package cn.tolim.brainid.mgt.service.app;

import cn.tolim.brainid.mgt.pojo.query.app.AppCertQuery;
import cn.tolim.brainid.mgt.pojo.result.app.AppCertListResult;
import java.util.List;

public interface AppCertService {

  List<AppCertListResult> getAppCertListResult(AppCertQuery query);
}
