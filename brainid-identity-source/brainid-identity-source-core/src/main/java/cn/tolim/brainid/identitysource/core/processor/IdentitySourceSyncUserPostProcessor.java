package cn.tolim.brainid.identitysource.core.processor;

import cn.tolim.brainid.communal.enums.TriggerType;
import cn.tolim.brainid.identitysource.core.domain.User;
import java.time.LocalDateTime;
import java.util.List;

public interface IdentitySourceSyncUserPostProcessor {

  void process(
      String batch,
      String identitySourceId,
      List<User> userList,
      LocalDateTime startTime,
      TriggerType triggerType);
}
