package cn.tolim.brainid.mgt.converter.app;

import cn.tolim.brainid.communal.entity.account.po.UserIdpBindPO;
import cn.tolim.brainid.mgt.pojo.result.app.UserIdpBindListResult;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class UserIdpBindConverter {

  public List<UserIdpBindListResult> userIdpBindEntityConvertToUserIdpBindListResult(
      Iterable<UserIdpBindPO> page) {
    List<UserIdpBindListResult> list = new ArrayList<>();
    for (UserIdpBindPO entity : page) {
      list.add(entityConvertToAppAccountResult(entity));
    }
    return list;
  }

  public UserIdpBindListResult entityConvertToAppAccountResult(UserIdpBindPO userIdpBindPo) {
    if (userIdpBindPo == null) {
      return null;
    }
    UserIdpBindListResult result = new UserIdpBindListResult();
    result.setId(userIdpBindPo.getId());
    result.setOpenId(userIdpBindPo.getOpenId());
    result.setIdpName(userIdpBindPo.getIdpName());
    result.setIdpType(userIdpBindPo.getIdpType());
    result.setBindTime(userIdpBindPo.getBindTime());
    return result;
  }
}
