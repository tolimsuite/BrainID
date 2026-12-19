package cn.tolim.brainid.application.jwt.converter;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.APP_CODE;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.JwtEndpointConstants.JWT_SSO_PATH;

import cn.tolim.brainid.application.jwt.pojo.AppJwtConfigGetResult;
import cn.tolim.brainid.application.jwt.pojo.AppJwtProtocolEndpoint;
import cn.tolim.brainid.application.jwt.pojo.AppJwtSaveConfigParam;
import cn.tolim.brainid.communal.entity.app.AppJwtConfigEntity;
import cn.tolim.brainid.communal.entity.app.po.AppJwtConfigPO;
import cn.tolim.brainid.core.context.ContextService;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.apache.commons.text.StringSubstitutor;
import org.springframework.stereotype.Component;

@Component
public class AppJwtConfigConverter {

  public AppJwtConfigEntity appJwtSaveConfigParamToEntity(AppJwtSaveConfigParam config) {
    if (config == null) {
      return null;
    }

    AppJwtConfigEntity entity = new AppJwtConfigEntity();
    entity.setRedirectUrl(config.getRedirectUrl());
    entity.setTargetLinkUrl(config.getTargetLinkUrl());
    entity.setBindingType(config.getBindingType());
    entity.setIdTokenSubjectType(config.getIdTokenSubjectType());
    entity.setIdTokenTimeToLive(Duration.ofSeconds(config.getIdTokenTimeToLive()));
    entity.setPostLogoutRedirectUri(config.getPostLogoutRedirectUri());
    return entity;
  }

  public AppJwtConfigGetResult entityConverterToFormConfigResult(AppJwtConfigPO po) {
    if (po == null) {
      return null;
    }
    AppJwtConfigGetResult result = new AppJwtConfigGetResult();
    if (po.getAppId() != null) {
      result.setAppId(po.getAppId());
    }
    result.setInitLoginUrl(po.getInitLoginUrl());
    result.setRedirectUrl(po.getRedirectUrl());
    result.setTargetLinkUrl(po.getTargetLinkUrl());
    result.setBindingType(po.getBindingType());
    result.setIdTokenSubjectType(po.getIdTokenSubjectType());
    result.setIdTokenTimeToLive(Objects.toString(po.getIdTokenTimeToLive().toSeconds(), ""));
    result.setPostLogoutRedirectUri(po.getPostLogoutRedirectUri());
    result.setProtocolEndpoint(getProtocolEndpointDomain(po.getAppCode()));
    return result;
  }

  private AppJwtProtocolEndpoint getProtocolEndpointDomain(String appCode) {

    AppJwtProtocolEndpoint domain = new AppJwtProtocolEndpoint();
    Map<String, String> variables = new HashMap<>(16);
    variables.put(APP_CODE, appCode);
    StringSubstitutor sub = new StringSubstitutor(variables, "{", "}");

    domain.setIdpSsoEndpoint(sub.replace(ContextService.getPortalPublicBaseUrl() + JWT_SSO_PATH));
    return domain;
  }
}
