package cn.tolim.brainid.portal.converter;

import cn.tolim.brainid.communal.entity.app.AppAccountEntity;
import cn.tolim.brainid.portal.pojo.request.AppAccountRequest;
import org.springframework.stereotype.Component;

@Component
public class AppAccountConverter {

  public AppAccountEntity toEntity(AppAccountRequest param) {
    AppAccountEntity entity = new AppAccountEntity();
    entity.setAppId(param.getAppId());
    entity.setAccount(param.getAccount());
    entity.setPassword(param.getPassword());
    entity.setDefaulted(param.getDefaulted());
    return entity;
  }
}
