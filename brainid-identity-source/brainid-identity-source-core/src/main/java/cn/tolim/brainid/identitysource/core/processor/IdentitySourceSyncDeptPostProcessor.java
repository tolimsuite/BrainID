package cn.tolim.brainid.identitysource.core.processor;

import cn.tolim.brainid.communal.enums.TriggerType;
import cn.tolim.brainid.identitysource.core.domain.Dept;
import java.time.LocalDateTime;
import java.util.List;

public interface IdentitySourceSyncDeptPostProcessor {

  void process(
      String batch,
      String identitySourceId,
      List<Dept> deptList,
      LocalDateTime startTime,
      TriggerType triggerType);
}
