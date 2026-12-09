package cn.tolim.brainid.communal.repository.app;

import cn.tolim.brainid.communal.entity.app.po.AppGroupPO;
import cn.tolim.brainid.communal.entity.app.query.AppGroupQueryParam;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AppGroupRepositoryCustomized {

  Page<AppGroupPO> getAppGroupList(AppGroupQueryParam query, Pageable pageable);

  List<AppGroupPO> getAppGroupList(List<String> subjectIds, AppGroupQueryParam query);

  Long getAppCount(List<String> subjectIds, String groupId);
}
