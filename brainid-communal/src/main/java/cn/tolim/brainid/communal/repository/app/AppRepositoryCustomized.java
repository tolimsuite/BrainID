package cn.tolim.brainid.communal.repository.app;

import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.entity.app.po.AppPO;
import cn.tolim.brainid.communal.entity.app.query.GetAppListQueryParam;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AppRepositoryCustomized {

  List<AppPO> getAppList(List<String> subjectIds);

  Page<AppEntity> getAppList(
      List<String> subjectIds, GetAppListQueryParam query, Pageable pageable);

  Long getAppCount(List<String> subjectIds);
}
