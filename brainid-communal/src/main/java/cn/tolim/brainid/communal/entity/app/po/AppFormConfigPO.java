package cn.tolim.brainid.communal.entity.app.po;

import cn.tolim.brainid.communal.entity.app.AppFormConfigEntity;
import cn.tolim.brainid.communal.enums.app.AuthorizationType;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class AppFormConfigPO extends AppFormConfigEntity {

  private String appCode;

  private String appName;

  private String appTemplate;

  private String clientId;

  private String clientSecret;

  private String initLoginUrl;

  private AuthorizationType authorizationType;

  private Boolean enabled;

  private Boolean configured;

  public AppFormConfigPO(
      AppFormConfigEntity config,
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
    super.setLoginUrl(config.getLoginUrl());
    super.setUsernameField(config.getUsernameField());
    super.setUsernameEncryptKey(config.getUsernameEncryptKey());
    super.setUsernameEncryptType(config.getUsernameEncryptType());
    super.setPasswordField(config.getPasswordField());
    super.setPasswordEncryptKey(config.getPasswordEncryptKey());
    super.setPasswordEncryptType(config.getPasswordEncryptType());
    super.setSubmitType(config.getSubmitType());
    super.setOtherField(config.getOtherField());

    super.setCreateBy(config.getCreateBy());
    super.setCreateTime(config.getCreateTime());
    super.setUpdateBy(config.getUpdateBy());
    super.setUpdateTime(config.getUpdateTime());
    super.setRemark(config.getRemark());
  }
}
