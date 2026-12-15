package cn.tolim.brainid.communal.entity.app.po;

import cn.tolim.brainid.communal.entity.app.AppCasConfigEntity;
import cn.tolim.brainid.communal.enums.app.AuthorizationType;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class AppCasConfigPO extends AppCasConfigEntity {

  private String appCode;

  private String appName;

  private String appTemplate;

  private String clientId;

  private String clientSecret;

  private String initLoginUrl;

  private AuthorizationType authorizationType;

  private Boolean enabled;

  private Boolean configured;

  public AppCasConfigPO(
      AppCasConfigEntity config,
      String appCode,
      String appName,
      String appTemplate,
      String clientId,
      String clientSecret,
      String initLoginUrl,
      AuthorizationType authorizationType,
      Boolean enabled,
      Boolean configured) {
    this.appCode = appCode;
    this.appName = appName;
    this.appTemplate = appTemplate;
    this.clientId = clientId;
    this.clientSecret = clientSecret;
    this.initLoginUrl = initLoginUrl;
    this.authorizationType = authorizationType;
    this.enabled = enabled;
    this.configured = configured;

    super.setAppId(config.getAppId());
    super.setServiceUrls(config.getServiceUrls());
    super.setTicketTimeToLive(config.getTicketTimeToLive());
    super.setPgtTimeToLive(config.getPgtTimeToLive());

    super.setCreateBy(config.getCreateBy());
    super.setCreateTime(config.getCreateTime());
    super.setUpdateBy(config.getUpdateBy());
    super.setUpdateTime(config.getUpdateTime());
    super.setRemark(config.getRemark());
  }
}
