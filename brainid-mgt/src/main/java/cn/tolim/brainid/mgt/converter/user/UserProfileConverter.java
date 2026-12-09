package cn.tolim.brainid.mgt.converter.user;

import cn.tolim.brainid.communal.entity.setting.AdministratorEntity;
import cn.tolim.brainid.mgt.pojo.update.user.UpdateUserInfoRequest;
import org.springframework.stereotype.Component;

@Component
public class UserProfileConverter {

  public AdministratorEntity userUpdateParamConvertToAdministratorEntity(
      UpdateUserInfoRequest param) {
    AdministratorEntity entity = new AdministratorEntity();
    entity.setFullName(param.getFullName());
    entity.setNickName(param.getNickName());
    entity.setAvatar(param.getAvatar());
    return entity;
  }
}
