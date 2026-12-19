package cn.tolim.brainid.communal.entity.app.po;

import cn.tolim.brainid.communal.entity.app.AppJwtConfigEntity;
import cn.tolim.brainid.communal.enums.app.AuthorizationType;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class AppJwtConfigPO extends AppJwtConfigEntity {

  private String appCode;

  private String appName;

  private String appTemplate;

  private String clientId;

  private String clientSecret;

  private String initLoginUrl;

  private AuthorizationType authorizationType;

  private Boolean enabled;

  private Boolean configured;

  public AppJwtConfigPO(
      AppJwtConfigEntity config,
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
    super.setRedirectUrl(config.getRedirectUrl());
    super.setTargetLinkUrl(config.getTargetLinkUrl());
    super.setBindingType(config.getBindingType());
    super.setIdTokenSubjectType(config.getIdTokenSubjectType());
    super.setIdTokenTimeToLive(config.getIdTokenTimeToLive());
    super.setPostLogoutRedirectUri(config.getPostLogoutRedirectUri());

    super.setCreateBy(config.getCreateBy());
    super.setCreateTime(config.getCreateTime());
    super.setUpdateBy(config.getUpdateBy());
    super.setUpdateTime(config.getUpdateTime());
    super.setRemark(config.getRemark());
  }
}
