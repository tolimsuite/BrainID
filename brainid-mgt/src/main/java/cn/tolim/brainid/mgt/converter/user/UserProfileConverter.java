package cn.tolim.brainid.mgt.converter.user;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.mgt.pojo.update.user.UpdateUserInfoRequest;
import org.springframework.stereotype.Component;

@Component
public class UserProfileConverter {

  public UserEntity userUpdateParamConvertToUserEntity(
      UpdateUserInfoRequest param) {
    UserEntity entity = new UserEntity();
    entity.setFullName(param.getFullName());
    entity.setNickName(param.getNickName());
    entity.setAvatar(param.getAvatar());
    return entity;
  }
}
