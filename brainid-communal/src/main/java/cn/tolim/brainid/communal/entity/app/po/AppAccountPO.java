package cn.tolim.brainid.communal.entity.app.po;

import cn.tolim.brainid.communal.entity.app.AppAccountEntity;
import cn.tolim.brainid.communal.enums.app.AppProtocol;
import cn.tolim.brainid.communal.enums.app.AppType;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

@EqualsAndHashCode(callSuper = true)
@Data
public class AppAccountPO extends AppAccountEntity {

  private String username;

  private String appName;

  private String appTemplate;

  private AppProtocol appProtocol;

  private AppType appType;

  public AppAccountPO(
      String id,
      String appId,
      String userId,
      String account,
      LocalDateTime createTime,
      Boolean defaulted,
      String username,
      String appName,
      AppType appType,
      String appTemplate,
      AppProtocol appProtocol) {

    super.setId(id);
    super.setAppId(appId);
    super.setUserId(userId);
    super.setAccount(account);
    super.setCreateTime(createTime);
    super.setDefaulted(defaulted);
    this.username = username;
    this.appName = appName;
    this.appType = appType;
    this.appTemplate = appTemplate;
    this.appProtocol = appProtocol;
  }

  public AppAccountPO(String id, String appId, String userId, String username, String appName) {
    super.setId(id);
    super.setAppId(appId);
    super.setUserId(userId);
    this.username = username;
    this.appName = appName;
  }
}
