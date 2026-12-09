package cn.tolim.brainid.mgt.service.app;

import cn.tolim.brainid.mgt.pojo.result.app.UserIdpBindListResult;
import java.util.List;

public interface UserIdpBindService {

  Boolean unbindUserIdpBind(String id);

  List<UserIdpBindListResult> getUserIdpBindList(String userId);
}
