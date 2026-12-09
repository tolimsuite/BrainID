package cn.tolim.brainid.application.form.converter;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.APP_CODE;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.FormEndpointConstants.FORM_SSO_PATH;

import cn.tolim.brainid.application.form.pojo.AppFormConfigGetResult;
import cn.tolim.brainid.application.form.pojo.AppFormProtocolEndpoint;
import cn.tolim.brainid.application.form.pojo.AppFormSaveConfigParam;
import cn.tolim.brainid.communal.entity.app.AppFormConfigEntity;
import cn.tolim.brainid.communal.entity.app.po.AppFormConfigPO;
import cn.tolim.brainid.core.context.ContextService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.text.StringSubstitutor;
import org.springframework.stereotype.Component;

@Component
public class AppFormConfigConverter {

  public AppFormConfigEntity appFormSaveConfigParamToEntity(AppFormSaveConfigParam config) {
    return new AppFormConfigEntity()
        .setLoginUrl(config.getLoginUrl())
        .setUsernameField(config.getUsernameField())
        .setPasswordField(config.getPasswordField())
        .setPasswordEncryptType(config.getPasswordEncryptType())
        .setPasswordEncryptKey(config.getPasswordEncryptKey())
        .setUsernameEncryptType(config.getUsernameEncryptType())
        .setUsernameEncryptKey(config.getUsernameEncryptKey())
        .setSubmitType(config.getSubmitType())
        .setOtherField(config.getOtherField());
  }

  public AppFormConfigGetResult entityConverterToFormConfigResult(AppFormConfigPO po) {
    if (po == null) {
      return null;
    }
    AppFormConfigGetResult result = new AppFormConfigGetResult();
    if (po.getAppId() != null) {
      result.setAppId(po.getAppId());
    }
    result.setInitLoginUrl(po.getInitLoginUrl());
    result.setLoginUrl(po.getLoginUrl());
    result.setUsernameField(po.getUsernameField());
    result.setPasswordField(po.getPasswordField());
    result.setPasswordEncryptType(po.getPasswordEncryptType());
    result.setPasswordEncryptKey(po.getPasswordEncryptKey());
    result.setUsernameEncryptType(po.getUsernameEncryptType());
    result.setUsernameEncryptKey(po.getUsernameEncryptKey());
    result.setSubmitType(po.getSubmitType());
    List<AppFormConfigEntity.OtherField> list = po.getOtherField();
    if (list != null) {
      result.setOtherField(new ArrayList<>(list));
    }
    result.setProtocolEndpoint(getProtocolEndpointDomain(po.getAppCode()));
    return result;
  }

  private AppFormProtocolEndpoint getProtocolEndpointDomain(String appCode) {

    AppFormProtocolEndpoint domain = new AppFormProtocolEndpoint();
    Map<String, String> variables = new HashMap<>(16);
    variables.put(APP_CODE, appCode);
    StringSubstitutor sub = new StringSubstitutor(variables, "{", "}");

    domain.setIdpSsoEndpoint(sub.replace(ContextService.getPortalPublicBaseUrl() + FORM_SSO_PATH));
    return domain;
  }
}
