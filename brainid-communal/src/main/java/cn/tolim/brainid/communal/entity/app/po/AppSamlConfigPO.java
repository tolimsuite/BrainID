package cn.tolim.brainid.communal.entity.app.po;

import cn.tolim.brainid.communal.entity.app.AppSamlConfigEntity;
import cn.tolim.brainid.communal.enums.app.AuthorizationType;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class AppSamlConfigPO extends AppSamlConfigEntity {

  private String appCode;

  private String appName;

  private String appTemplate;

  private String clientId;

  private String clientSecret;

  private String initLoginUrl;

  private AuthorizationType authorizationType;

  private Boolean enabled;

  private Boolean configured;

  public AppSamlConfigPO(
      AppSamlConfigEntity config,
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
    super.setSpEntityId(config.getSpEntityId());
    super.setAcsUrl(config.getAcsUrl());
    super.setNameIdFormat(config.getNameIdFormat());
    super.setNameIdValueType(config.getNameIdValueType());
    super.setAssertionTimeToLive(config.getAssertionTimeToLive());
    super.setSignAssertion(config.getSignAssertion());
    super.setSloUrl(config.getSloUrl());
    super.setSpSigningCertificate(config.getSpSigningCertificate());
    super.setRequireSignedRequests(config.getRequireSignedRequests());
    super.setEncryptAssertion(config.getEncryptAssertion());
    super.setSpEncryptionCertificate(config.getSpEncryptionCertificate());

    super.setCreateBy(config.getCreateBy());
    super.setCreateTime(config.getCreateTime());
    super.setUpdateBy(config.getUpdateBy());
    super.setUpdateTime(config.getUpdateTime());
    super.setRemark(config.getRemark());
  }
}
