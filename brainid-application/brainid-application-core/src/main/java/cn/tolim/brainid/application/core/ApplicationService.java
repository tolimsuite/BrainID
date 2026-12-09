package cn.tolim.brainid.application.core;

import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.enums.app.AppProtocol;
import cn.tolim.brainid.communal.enums.app.AppType;
import cn.tolim.brainid.communal.enums.app.AuthorizationType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.transaction.annotation.Transactional;

public interface ApplicationService {

  String getCode();

  String getName();

  String getDescription();

  AppType getType();

  AppProtocol getProtocol();

  default Object getFormSchema() {
    return null;
  }

  String getBase64Icon();

  @Transactional(rollbackFor = Exception.class)
  default String create(String name, String icon, String remark) {
    return create(name, icon, remark, new ArrayList<>());
  }

  @Transactional(rollbackFor = Exception.class)
  String create(String name, String icon, String remark, List<String> groups);

  void delete(String appId);

  @Transactional(rollbackFor = Exception.class)
  void saveConfig(String appId, Map<String, Object> config);

  Object getConfig(String appId);

  AppAccount getDefaultAppAccount(String appId, String userId);

  AppEntity createApp(String name, String icon, String remark, AuthorizationType authorizationType);

  AppEntity createApp(
      String name,
      String icon,
      String remark,
      List<String> groups,
      AuthorizationType authorizationType);
}
